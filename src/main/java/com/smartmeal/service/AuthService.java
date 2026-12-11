package com.smartmeal.service;

import com.smartmeal.dto.LoginResponse;
import com.smartmeal.dto.MemberRequest;
import com.smartmeal.dto.UserResponse;
import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.exception.AuthenticationException;
import com.smartmeal.exception.DuplicateUserException;
import com.smartmeal.exception.NotFoundException;
import com.smartmeal.interfaces.Notifiable;
import com.smartmeal.model.Admin;
import com.smartmeal.model.Manager;
import com.smartmeal.model.Member;
import com.smartmeal.model.User;
import com.smartmeal.repository.TransactionRepository;
import com.smartmeal.repository.UserRepository;
import com.smartmeal.util.MoneyUtils;
import com.smartmeal.util.PasswordHasher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Application service for users and authentication (Spring-managed bean).
 *
 * <p>
 * Differences from the in-memory {@code UserService}: this one persists to
 * the database through {@link UserRepository} and returns DTOs instead of
 * domain
 * objects, so the REST layer never leaks internal state.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Exception handling with Spring: our custom checked
 * exceptions are caught here and translated into Spring's runtime exceptions,
 * which {@code GlobalExceptionHandler} turns into clean HTTP responses.
 * </p>
 */
@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final DomainMapper mapper;
    private final MealAccountService mealAccountService;

    public AuthService(UserRepository userRepository,
            TransactionRepository transactionRepository,
            DomainMapper mapper,
            MealAccountService mealAccountService) {
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.mapper = mapper;
        this.mealAccountService = mealAccountService;
    }

    // ------------------------------------------------------------------
    // Login
    // ------------------------------------------------------------------
    /**
     * Verifies credentials and returns the login payload.
     *
     * @throws AuthenticationException (checked - translated below) on bad input
     */
    @Transactional
    public LoginResponse login(String username, String rawPassword) {
        UserEntity entity = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));
        if (!entity.isActive()) {
            throw new IllegalArgumentException("This account is deactivated. Contact the mess admin.");
        }
        if (subscriptionExpired(entity)) {
            throw new IllegalArgumentException(
                    "Your subscription has expired. Please contact the admin to renew.");
        }
        if (messDeactivated(entity)) {
            throw new IllegalArgumentException(
                    "This mess is deactivated. Please contact the admin.");
        }
        if (!PasswordHasher.matches(rawPassword, entity.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        if (PasswordHasher.needsUpgrade(entity.getPasswordHash())) {
            entity.setPasswordHash(PasswordHasher.hash(rawPassword));
            userRepository.save(entity);
        }
        User user = mapper.toDomain(entity);
        Long messOwnerId = entity.getMessOwnerId() != null ? entity.getMessOwnerId() : entity.getId();
        String badge = switch (entity.getRole()) {
            case ADMIN -> "SUPER ADMIN";
            case MANAGER -> "MANAGER";
            case MEMBER -> "MEMBER";
            case STAFF -> "STAFF";
        };
        String messName = entity.getMessName();
        if ((messName == null || messName.isBlank()) && !messOwnerId.equals(entity.getId())) {
            messName = userRepository.findById(messOwnerId)
                    .map(UserEntity::getMessName).orElse(null);
        }
        return new LoginResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRoleName(),
                badge,
                user.getDashboardTitle(),
                user.describePermissions(),
                user.isAdminLevel(),
                messOwnerId,
                entity.getRole() == UserRole.ADMIN,
                messName);
    }

    /**
     * True when the mess this account belongs to is owned by a manager whose
     * subscription has run out. The super admin's own mess never expires.
     */
    private boolean subscriptionExpired(UserEntity entity) {
        UserEntity owner = entity;
        if (entity.getMessOwnerId() != null && !entity.getMessOwnerId().equals(entity.getId())) {
            owner = userRepository.findById(entity.getMessOwnerId()).orElse(entity);
        }
        return owner.getRole() == UserRole.MANAGER
                && owner.getSubscriptionEndsAt() != null
                && java.time.LocalDate.now().isAfter(owner.getSubscriptionEndsAt());
    }

    /** True when the mess owner (manager) was deactivated by the super admin. */
    private boolean messDeactivated(UserEntity entity) {
        if (entity.getMessOwnerId() == null || entity.getMessOwnerId().equals(entity.getId())) {
            return false;
        }
        return userRepository.findById(entity.getMessOwnerId())
                .map(owner -> owner.getRole() == UserRole.MANAGER && !owner.isActive())
                .orElse(false);
    }

    /** Kept to show how the checked exception would be handled explicitly. */
    @Transactional
    public User authenticate(String username, String rawPassword) throws AuthenticationException {
        UserEntity entity = userRepository.findByUsernameIgnoreCase(username).orElse(null);
        if (entity == null || !PasswordHasher.matches(rawPassword, entity.getPasswordHash())) {
            throw new AuthenticationException("Invalid username or password");
        }
        if (PasswordHasher.needsUpgrade(entity.getPasswordHash())) {
            entity.setPasswordHash(PasswordHasher.hash(rawPassword));
            userRepository.save(entity);
        }
        return mapper.toDomain(entity);
    }

    // ------------------------------------------------------------------
    // Member management (admin)
    // ------------------------------------------------------------------
    @Transactional(readOnly = true)
    public List<UserResponse> listMembers(String month, Long messOwnerId) {
        java.time.YearMonth ym = MonthSupport.parse(month);
        List<UserResponse> result = new ArrayList<>();
        for (UserEntity entity : userRepository.findByMessOwnerIdOrderByRoleAscFullNameAsc(messOwnerId)) {
            result.add(toResponse(entity, ym));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public UserResponse getMember(Long id, String month, Long messOwnerId) {
        UserEntity entity = requireEntity(id);
        requireSameMess(entity, messOwnerId);
        return toResponse(entity, MonthSupport.parse(month));
    }

    /** Creates a member or manager account. */
    public UserResponse createMember(MemberRequest request, Long messOwnerId) {
        if (userRepository.existsByUsernameIgnoreCase(request.username())) {
            try {
                throw new DuplicateUserException(request.username());
            } catch (DuplicateUserException e) {
                // translate the custom checked exception into a runtime one
                throw new IllegalArgumentException(e.getMessage(), e);
            }
        }
        String password = request.password();
        if (password == null || password.isBlank() || password.length() < 4 || password.length() > 72
                || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("A password of 4 to 72 characters is required");
        }
        UserRole role = "MANAGER".equalsIgnoreCase(request.role()) ? UserRole.MANAGER : UserRole.MEMBER;

        User domain = role == UserRole.MANAGER
                ? new Manager(request.username(), PasswordHasher.hash(password), request.fullName(),
                        request.phone(), request.roomNo())
                : new Member(request.username(), PasswordHasher.hash(password), request.fullName(),
                        request.phone(), request.roomNo());

        UserEntity entity = mapper.toEntity(domain);
        entity.setMessOwnerId(messOwnerId);
        UserEntity saved = userRepository.save(entity);
        return toResponse(saved, java.time.YearMonth.now());
    }

    /** Updates name, phone, room, password or active flag. */
    public UserResponse updateMember(Long id, MemberRequest request, Long messOwnerId) {
        UserEntity entity = requireEntity(id);
        requireSameMess(entity, messOwnerId);
        if (!entity.getUsername().equalsIgnoreCase(request.username())
                && userRepository.existsByUsernameIgnoreCase(request.username())) {
            throw new IllegalArgumentException("Username '" + request.username() + "' is already taken");
        }
        entity.setFullName(request.fullName());
        entity.setPhone(request.phone());
        entity.setRoomNo(request.roomNo());
        if (request.password() != null && !request.password().isBlank()) {
            if (request.password().length() < 4 || request.password().length() > 72
                    || request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
                throw new IllegalArgumentException("Password must be 4 to 72 characters");
            }
            entity.setPasswordHash(PasswordHasher.hash(request.password()));
        }
        return toResponse(userRepository.save(entity), java.time.YearMonth.now());
    }

    /** Changes the signed-in user's own password after verifying the current one. */
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        UserEntity entity = requireEntity(userId);
        if (!PasswordHasher.matches(currentPassword, entity.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        validatePassword(newPassword);
        if (PasswordHasher.matches(newPassword, entity.getPasswordHash())) {
            throw new IllegalArgumentException("New password must be different from the current password");
        }
        entity.setPasswordHash(PasswordHasher.hash(newPassword));
        userRepository.save(entity);
    }

    /** Admin reset: sets a member's password without knowing the old one. */
    public void resetPassword(Long userId, String newPassword, Long messOwnerId) {
        UserEntity entity = requireEntity(userId);
        requireSameMess(entity, messOwnerId);
        validatePassword(newPassword);
        entity.setPasswordHash(PasswordHasher.hash(newPassword));
        userRepository.save(entity);
    }

    private static void validatePassword(String password) {
        if (password == null || password.isBlank() || password.length() < 4 || password.length() > 72
                || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be 4 to 72 characters");
        }
    }

    /** Soft delete: sets active = false (history of the member is preserved). */
    public void deactivateMember(Long id, Long messOwnerId) {
        UserEntity entity = requireEntity(id);
        requireSameMess(entity, messOwnerId);
        entity.setActive(false);
        userRepository.save(entity);
    }

    /**
     * Undoes a soft delete: sets active = true again, so the member can sign in.
     * Meals and transactions were never removed, so nothing else is needed.
     *
     * @throws IllegalArgumentException when the account is already active
     */
    public void activateMember(Long id, Long messOwnerId) {
        UserEntity entity = requireEntity(id);
        requireSameMess(entity, messOwnerId);
        if (entity.isActive()) {
            throw new IllegalArgumentException(
                    "Account '" + entity.getUsername() + "' is already active");
        }
        entity.setActive(true);
        userRepository.save(entity);
    }

    /**
     * Hard delete including all meals and transactions of the member.
     *
     * @throws IllegalArgumentException when the user is not a member
     */
    public void deleteMember(Long id, Long messOwnerId) {
        UserEntity entity = requireEntity(id);
        requireSameMess(entity, messOwnerId);
        if (entity.getRole() == UserRole.ADMIN) {
            throw new IllegalArgumentException("An admin account cannot be deleted");
        }
        // MealEntity/TransactionEntity only store the member id (no FK cascade),
        // so their rows must be removed before the account or they become orphans.
        mealAccountService.deleteMealsOfMember(id);
        transactionRepository.deleteByMemberId(id);
        userRepository.delete(entity);
    }

    @Transactional(readOnly = true)
    public User getUserDomain(Long id) {
        return mapper.toDomain(requireEntity(id));
    }

    @Transactional(readOnly = true)
    public Optional<UserEntity> findByUsername(String username) {
        return userRepository.findByUsernameIgnoreCase(username);
    }

    /**
     * Sends a message to every Notifiable user (interface demo over the DB).
     *
     * @return how many users received it
     */
    public int broadcast(String message, Long messOwnerId) {
        int count = 0;
        for (UserEntity entity : userRepository.findByMessOwnerIdOrderByRoleAscFullNameAsc(messOwnerId)) {
            User user = mapper.toDomain(entity);
            if (user instanceof Notifiable notifiable) {
                notifiable.notify(message);
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------
    /** A manager may only touch accounts of their own mess. */
    static void requireSameMess(UserEntity entity, Long messOwnerId) {
        if (messOwnerId == null || !messOwnerId.equals(entity.getMessOwnerId())) {
            throw new IllegalArgumentException("That account belongs to another mess");
        }
    }

    public UserEntity requireEntity(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("No user with id " + id));
    }

    public UserResponse toResponse(UserEntity entity, java.time.YearMonth month) {
        User user = mapper.toDomain(entity);
        if (user instanceof Member member) {
            int meals = mealAccountService.mealsOfMemberInMonth(member.getId(), month);
            BigDecimal deposit = transactionRepository
                    .sumByKindAndMemberBetween(com.smartmeal.entity.TransactionKind.DEPOSIT,
                            member.getId(), month.atDay(1), month.atEndOfMonth());
            BigDecimal rate = mealAccountService.currentMealRate(month, entity.getMessOwnerId());
            BigDecimal cost = rate.multiply(BigDecimal.valueOf(meals));
            BigDecimal due = cost.subtract(deposit);
            return new UserResponse(member.getId(), member.getUsername(), member.getFullName(),
                    member.getPhone(), member.getRoleName(), member.getRoomNo(), null, null,
                    member.isActive(), MoneyUtils.toMoney(deposit).getAmount(), meals,
                    MoneyUtils.toMoney(cost).getAmount(), MoneyUtils.toMoney(due).getAmount());
        }
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getPhone(),
                user.getRoleName(),
                null,
                user instanceof Admin admin ? admin.getMessName() : null,
                null,
                true, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
