package com.smartmeal.service;

import com.smartmeal.entity.ManagerRegistrationRequestEntity;
import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.exception.NotFoundException;
import com.smartmeal.repository.ManagerRegistrationRequestRepository;
import com.smartmeal.entity.SubscriptionPaymentEntity;
import com.smartmeal.repository.SubscriptionPaymentRepository;
import com.smartmeal.repository.UserRepository;
import com.smartmeal.util.PasswordHasher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * "Register as Meal Manager" applications and their approval.
 *
 * <p>
 * A registration only stores a pending request — the applicant cannot sign
 * in. When the super admin approves, a MANAGER account is created whose
 * {@code messOwnerId} is its own id: a brand-new, completely empty mess that
 * shares no members, meals or money with any other mess. Rejecting deletes
 * the request.
 * </p>
 */
@Service
@Transactional
public class RegistrationService {

    private final ManagerRegistrationRequestRepository requests;
    private final UserRepository users;
    private final SubscriptionPaymentRepository payments;

    public RegistrationService(ManagerRegistrationRequestRepository requests, UserRepository users,
            SubscriptionPaymentRepository payments) {
        this.requests = requests;
        this.users = users;
        this.payments = payments;
    }

    /** Stores a pending application after validating the chosen username. */
    public void register(String fullName, String username, String password,
            String phone, String messName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Your name is required");
        }
        if (username == null || username.isBlank() || username.trim().length() < 3) {
            throw new IllegalArgumentException("Choose a username of at least 3 characters");
        }
        if (password == null || password.length() < 4 || password.length() > 72
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be 4 to 72 characters");
        }
        String cleanUsername = username.trim();
        if (users.existsByUsernameIgnoreCase(cleanUsername)
                || requests.existsByUsernameIgnoreCase(cleanUsername)) {
            throw new IllegalArgumentException("Username '" + cleanUsername + "' is already taken");
        }
        ManagerRegistrationRequestEntity request = new ManagerRegistrationRequestEntity();
        request.setFullName(fullName.trim());
        request.setUsername(cleanUsername);
        request.setPasswordHash(PasswordHasher.hash(password));
        request.setPhone(phone == null || phone.isBlank() ? null : phone.trim());
        request.setMessName(messName == null || messName.isBlank() ? null : messName.trim());
        requests.save(request);
    }

    @Transactional(readOnly = true)
    public List<ManagerRegistrationRequestEntity> pendingRequests() {
        return requests.findAllByOrderByCreatedAtAsc();
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return requests.count();
    }

    /**
     * Approves an application: creates the manager account as owner of a new
     * empty mess and removes the request.
     */
    public UserEntity approve(Long requestId) {
        return approve(requestId, null);
    }

    /** Approve and record the first subscription payment (amount may be null). */
    public UserEntity approve(Long requestId, java.math.BigDecimal amount) {
        if (amount != null && amount.signum() < 0) {
            throw new IllegalArgumentException("Amount cannot be negative");
        }
        ManagerRegistrationRequestEntity request = requireRequest(requestId);
        if (users.existsByUsernameIgnoreCase(request.getUsername())) {
            throw new IllegalArgumentException(
                    "Username '" + request.getUsername() + "' is already taken");
        }
        UserEntity manager = new UserEntity();
        manager.setUsername(request.getUsername());
        manager.setPasswordHash(request.getPasswordHash());
        manager.setFullName(request.getFullName());
        manager.setPhone(request.getPhone());
        manager.setRole(UserRole.MANAGER);
        manager.setMessName(request.getMessName());
        manager.setActive(true);
        manager.setSubscriptionEndsAt(java.time.LocalDate.now().plusMonths(1));
        manager = users.save(manager);
        // owner of their own brand-new mess: every query scopes to this id
        manager.setMessOwnerId(manager.getId());
        manager = users.save(manager);
        requests.delete(request);
        SubscriptionPaymentEntity payment = new SubscriptionPaymentEntity();
        payment.setManagerId(manager.getId());
        payment.setManagerName(manager.getFullName());
        payment.setUsername(manager.getUsername());
        payment.setKind("FIRST_SUBSCRIPTION");
        payment.setMonths(1);
        payment.setAmount(amount);
        payment.setSubscriptionEndsAt(manager.getSubscriptionEndsAt());
        payments.save(payment);
        return manager;
    }

    /** Rejects an application: the request is deleted, no account is made. */
    public void reject(Long requestId) {
        requests.delete(requireRequest(requestId));
    }

    private ManagerRegistrationRequestEntity requireRequest(Long id) {
        return requests.findById(id)
                .orElseThrow(() -> new NotFoundException("No registration request with id " + id));
    }
}
