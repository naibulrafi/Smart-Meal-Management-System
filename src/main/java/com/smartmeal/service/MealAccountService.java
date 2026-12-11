package com.smartmeal.service;

import com.smartmeal.dto.ExpenseRequest;
import com.smartmeal.dto.MealRequest;
import com.smartmeal.dto.MealResponse;
import com.smartmeal.entity.MealEntity;
import com.smartmeal.entity.TransactionEntity;
import com.smartmeal.entity.TransactionKind;
import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.exception.InvalidAmountException;
import com.smartmeal.exception.InvalidMealException;
import com.smartmeal.exception.UserNotFoundException;
import com.smartmeal.interfaces.MealManageable;
import com.smartmeal.model.Money;
import com.smartmeal.repository.MealRepository;
import com.smartmeal.repository.TransactionRepository;
import com.smartmeal.repository.UserRepository;
import com.smartmeal.util.MoneyUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The heart of the backend: meal book and money movements on top of JPA.
 *
 * <p>
 * SYLLABUS ----- Interface implementation: this class implements
 * {@code MealManageable}, so the controller can talk to it through the
 * interface. The earlier in-memory {@code MessAccount} is a second
 * implementation of the same contract - you can compare them.
 * </p>
 *
 * <p>
 * All money maths is BigDecimal. The meal rate is computed on the fly for
 * the requested month, so it is always up to date.
 * </p>
 */
@Service
@Transactional
public class MealAccountService implements MealManageable {

    private final UserRepository userRepository;
    private final MealRepository mealRepository;
    private final TransactionRepository transactionRepository;

    public MealAccountService(UserRepository userRepository,
            MealRepository mealRepository,
            TransactionRepository transactionRepository) {
        this.userRepository = userRepository;
        this.mealRepository = mealRepository;
        this.transactionRepository = transactionRepository;
    }

    // ==================================================================
    // Meals
    // ==================================================================
    /**
     * Adds or replaces the meal record of one member for one day.
     *
     * @throws InvalidMealException from the custom exception hierarchy (the
     *                              integration test exercises this)
     */
    public MealResponse saveMeal(MealRequest request, Long messOwnerId) {
        validateMealDate(request.date());
        if (request.breakfast() < 0 || request.lunch() < 0 || request.dinner() < 0) {
            throw failMeal("Meal counts cannot be negative");
        }
        UserEntity member = requireMember(request.memberId());
        requireSameMess(member, messOwnerId);

        MealEntity meal = mealRepository.findByMemberIdAndMealDate(request.memberId(), request.date())
                .orElseGet(() -> new MealEntity(request.memberId(), request.date(), 0, 0, 0, request.note()));
        meal.setMessOwnerId(messOwnerId);
        meal.setBreakfast(request.breakfast());
        meal.setLunch(request.lunch());
        meal.setDinner(request.dinner());
        meal.setNote(request.note());
        return toResponse(mealRepository.save(meal), member);
    }

    /**
     * Sets the same meal counts for every active member of the mess on one
     * day (bulk entry). Existing records for that day are overwritten;
     * individual corrections can be made afterwards with saveMeal.
     *
     * @return how many members were updated
     */
    public int saveMealForAll(LocalDate date, int breakfast, int lunch, int dinner,
            Long messOwnerId) {
        validateMealDate(date);
        if (breakfast < 0 || lunch < 0 || dinner < 0) {
            throw failMeal("Meal counts cannot be negative");
        }
        int updated = 0;
        for (UserEntity member : userRepository.findByMessOwnerIdOrderByRoleAscFullNameAsc(messOwnerId)) {
            if (!member.isActive()
                    || (member.getRole() != UserRole.MEMBER && member.getRole() != UserRole.MANAGER)) {
                continue;
            }
            saveMeal(new MealRequest(member.getId(), date, breakfast, lunch, dinner, null),
                    messOwnerId);
            updated++;
        }
        return updated;
    }

    /** One meal record of the caller's mess, for the edit form. */
    @Transactional(readOnly = true)
    public MealEntity getMeal(Long mealId, Long messOwnerId) {
        MealEntity meal = mealRepository.findById(mealId)
                .orElseThrow(() -> new IllegalArgumentException("No meal record with id " + mealId));
        if (!messOwnerId.equals(meal.getMessOwnerId())) {
            throw new IllegalArgumentException("That meal record belongs to another mess");
        }
        return meal;
    }

    /** Removes a meal row of the caller's own mess. */
    public void deleteMeal(Long mealId, Long messOwnerId) {
        MealEntity meal = mealRepository.findById(mealId)
                .orElseThrow(() -> new IllegalArgumentException("No meal record with id " + mealId));
        if (!messOwnerId.equals(meal.getMessOwnerId())) {
            throw new IllegalArgumentException("That meal record belongs to another mess");
        }
        mealRepository.delete(meal);
    }

    /** Removes every meal row of one member (used by the hard member delete). */
    public int deleteMealsOfMember(Long memberId) {
        return mealRepository.deleteByMemberId(memberId);
    }

    @Transactional(readOnly = true)
    public List<MealResponse> listMeals(String month, Long memberId, Long messOwnerId) {
        YearMonth ym = MonthSupport.parse(month);
        List<MealResponse> result = new ArrayList<>();
        for (MealEntity meal : mealRepository
                .findByMessOwnerIdAndMealDateBetweenOrderByMealDateAscMemberIdAsc(
                        messOwnerId, ym.atDay(1), ym.atEndOfMonth())) {
            if (memberId != null && !memberId.equals(meal.getMemberId())) {
                continue;
            }
            UserEntity user = userRepository.findById(meal.getMemberId()).orElse(null);
            result.add(toResponse(meal, user));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<MealResponse> todayMeals(Long messOwnerId) {
        LocalDate today = LocalDate.now();
        // one row per member per day: record breakfast+lunch+dinner in a single save
        // (saveMeal replaces the day), because Recalculate Summary sums the rows
        return mealRepository.findByMessOwnerIdAndMealDateBetweenOrderByMealDateAscMemberIdAsc(
                        messOwnerId, today, today).stream()
                .collect(Collectors.groupingBy(MealEntity::getMemberId,
                        java.util.LinkedHashMap::new, Collectors.toList()))
                .entrySet().stream()
                .map(entry -> {
                    List<MealEntity> rows = entry.getValue();
                    MealEntity head = rows.get(0);
                    int breakfast = rows.stream().mapToInt(MealEntity::getBreakfast).sum();
                    int lunch = rows.stream().mapToInt(MealEntity::getLunch).sum();
                    int dinner = rows.stream().mapToInt(MealEntity::getDinner).sum();
                    MealEntity merged = new MealEntity(head.getMemberId(), head.getMealDate(),
                            breakfast, lunch, dinner, head.getNote());
                    merged.setId(head.getId());
                    UserEntity user = userRepository.findById(head.getMemberId()).orElse(null);
                    return toResponse(merged, user);
                })
                .collect(Collectors.toList());
    }

    // MealManageable implementation -------------------------------------
    @Override
    public com.smartmeal.model.MealRecord recordMeal(Long memberId, LocalDate date,
            int breakfast, int lunch, int dinner)
            throws InvalidMealException, UserNotFoundException {
        validateMealDate(date);
        UserEntity member = userRepository.findById(memberId)
                .orElseThrow(() -> new UserNotFoundException("No member with id " + memberId));
        MealEntity meal = mealRepository.findByMemberIdAndMealDate(memberId, date)
                .orElseGet(() -> new MealEntity(memberId, date, 0, 0, 0, null));
        meal.setBreakfast(breakfast);
        meal.setLunch(lunch);
        meal.setDinner(dinner);
        meal.setMessOwnerId(member.getMessOwnerId());
        MealEntity saved = mealRepository.save(meal);

        com.smartmeal.model.Member domainMember = new com.smartmeal.model.Member(member.getId(), member.getUsername(),
                member.getPasswordHash(),
                member.getFullName(), member.getPhone(), member.getRoomNo(), member.isActive());
        return new com.smartmeal.model.MealRecord(saved.getId(), domainMember, saved.getMealDate(),
                saved.getBreakfast(), saved.getLunch(), saved.getDinner());
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.smartmeal.model.MealRecord> mealsOf(Long memberId) {
        UserEntity member = userRepository.findById(memberId).orElse(null);
        if (member == null) {
            return List.of();
        }
        List<com.smartmeal.model.MealRecord> result = new ArrayList<>();
        for (MealEntity meal : mealRepository.findByMemberIdOrderByMealDateDesc(memberId)) {
            result.add(new com.smartmeal.model.MealRecord(meal.getId(),
                    new com.smartmeal.model.Member(member.getId(), member.getUsername(), member.getPasswordHash(),
                            member.getFullName(), member.getPhone(), member.getRoomNo(), member.isActive()),
                    meal.getMealDate(), meal.getBreakfast(), meal.getLunch(), meal.getDinner()));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal totalMealsOf(Long memberId, int year, int month) {
        return BigDecimal.valueOf(mealsOfMemberInMonth(memberId, YearMonth.of(year, month)));
    }

    @Transactional(readOnly = true)
    public int mealsOfMemberInMonth(Long memberId, YearMonth month) {
        return (int) mealRepository.sumMealsOfMemberBetween(memberId, month.atDay(1), month.atEndOfMonth());
    }

    @Transactional(readOnly = true)
    public int totalMealsInMonth(YearMonth month, Long messOwnerId) {
        return (int) mealRepository.sumMealsBetween(messOwnerId, month.atDay(1), month.atEndOfMonth());
    }

    // ==================================================================
    // Money: deposits and expenses
    // ==================================================================
    /** Records a deposit from a member. */
    public TransactionEntity addDeposit(Long memberId, LocalDate date, BigDecimal amount,
            String paymentMethod, String note, Long messOwnerId) {
        requireSameMess(requireMember(memberId), messOwnerId);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw failAmount("Deposit must be greater than zero");
        }
        TransactionEntity tx = new TransactionEntity(TransactionKind.DEPOSIT, date, amount);
        tx.setMemberId(memberId);
        tx.setMessOwnerId(messOwnerId);
        tx.setPaymentMethod(paymentMethod);
        tx.setNote(note);
        return transactionRepository.save(tx);
    }

    /** Records a bazar purchase or another expense. */
    public TransactionEntity addExpense(ExpenseRequest request, Long messOwnerId) {
        TransactionKind kind = "BAZAR".equalsIgnoreCase(request.kind())
                ? TransactionKind.BAZAR
                : TransactionKind.OTHER_EXPENSE;
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw failAmount("Expense must be greater than zero");
        }
        TransactionEntity tx = new TransactionEntity(kind, request.date(), request.amount());
        tx.setMessOwnerId(messOwnerId);
        tx.setCategory(request.category());
        tx.setCounterparty(request.marketOrVendor());
        tx.setNote(request.note());
        return transactionRepository.save(tx);
    }

    /** One transaction of the caller's mess, for the edit form. */
    @Transactional(readOnly = true)
    public TransactionEntity getTransaction(Long id, Long messOwnerId) {
        TransactionEntity tx = transactionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No transaction with id " + id));
        if (!messOwnerId.equals(tx.getMessOwnerId())) {
            throw new IllegalArgumentException("That entry belongs to another mess");
        }
        return tx;
    }

    /** Edits a deposit in place (delete remains available for wrong entries). */
    public TransactionEntity updateDeposit(Long id, Long memberId, LocalDate date,
            BigDecimal amount, String paymentMethod, String note, Long messOwnerId) {
        TransactionEntity tx = getTransaction(id, messOwnerId);
        if (tx.getKind() != TransactionKind.DEPOSIT) {
            throw new IllegalArgumentException("That entry is not a deposit");
        }
        requireSameMess(requireMember(memberId), messOwnerId);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw failAmount("Deposit must be greater than zero");
        }
        tx.setMemberId(memberId);
        tx.setTxDate(date);
        tx.setAmount(amount);
        tx.setPaymentMethod(paymentMethod);
        tx.setNote(note);
        return transactionRepository.save(tx);
    }

    /** Edits a bazar/other expense in place. */
    public TransactionEntity updateExpense(Long id, ExpenseRequest request, Long messOwnerId) {
        TransactionEntity tx = getTransaction(id, messOwnerId);
        if (tx.getKind() == TransactionKind.DEPOSIT) {
            throw new IllegalArgumentException("That entry is not an expense");
        }
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw failAmount("Expense must be greater than zero");
        }
        tx.setKind("BAZAR".equalsIgnoreCase(request.kind())
                ? TransactionKind.BAZAR
                : TransactionKind.OTHER_EXPENSE);
        tx.setTxDate(request.date());
        tx.setAmount(request.amount());
        tx.setCategory(request.category());
        tx.setCounterparty(request.marketOrVendor());
        tx.setNote(request.note());
        return transactionRepository.save(tx);
    }

    public void deleteTransaction(Long id, Long messOwnerId) {
        TransactionEntity tx = transactionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No transaction with id " + id));
        if (!messOwnerId.equals(tx.getMessOwnerId())) {
            throw new IllegalArgumentException("That entry belongs to another mess");
        }
        transactionRepository.delete(tx);
    }

    @Transactional(readOnly = true)
    public List<TransactionEntity> transactionsInMonth(YearMonth month, Long messOwnerId) {
        return transactionRepository.findByMessOwnerIdAndTxDateBetweenOrderByTxDateDescIdDesc(
                messOwnerId, month.atDay(1), month.atEndOfMonth());
    }

    @Transactional(readOnly = true)
    public List<TransactionEntity> transactionsOfMember(Long memberId) {
        return transactionRepository.findByMemberIdOrderByTxDateDescIdDesc(memberId);
    }

    // ==================================================================
    // Rate and balances
    // ==================================================================
    public BigDecimal totalDeposit(YearMonth month, Long messOwnerId) {
        return transactionRepository.sumByKindBetween(messOwnerId, TransactionKind.DEPOSIT,
                month.atDay(1), month.atEndOfMonth());
    }

    public BigDecimal totalBazar(YearMonth month, Long messOwnerId) {
        return transactionRepository.sumByKindBetween(messOwnerId, TransactionKind.BAZAR,
                month.atDay(1), month.atEndOfMonth());
    }

    public BigDecimal totalOtherExpense(YearMonth month, Long messOwnerId) {
        return transactionRepository.sumByKindBetween(messOwnerId, TransactionKind.OTHER_EXPENSE,
                month.atDay(1), month.atEndOfMonth());
    }

    public BigDecimal totalExpense(YearMonth month, Long messOwnerId) {
        return totalBazar(month, messOwnerId).add(totalOtherExpense(month, messOwnerId));
    }

    /**
     * mealRate = total expense / total meals (delegates to the pure Java
     * calculator).
     */
    public BigDecimal currentMealRate(YearMonth month, Long messOwnerId) {
        return MealCalculator.calculateMealRate(MoneyUtils.toMoney(totalExpense(month, messOwnerId)),
                totalMealsInMonth(month, messOwnerId)).getAmount();
    }

    // ==================================================================
    // Helpers
    // ==================================================================
    private void validateMealDate(LocalDate date) {
        if (date == null) {
            throw failMeal("Meal date is required");
        }
        if (date.isAfter(LocalDate.now())) {
            throw failMeal("You cannot record meals for a future date (" + date + ")");
        }
    }

    /** A manager may only touch members of their own mess. */
    private void requireSameMess(UserEntity member, Long messOwnerId) {
        if (messOwnerId == null || !messOwnerId.equals(member.getMessOwnerId())) {
            throw new IllegalArgumentException("That member belongs to another mess");
        }
    }

    private UserEntity requireMember(Long memberId) {
        UserEntity user = userRepository.findById(memberId)
                .orElseThrow(() -> new IllegalArgumentException("No member with id " + memberId));
        if (user.getRole() == UserRole.ADMIN) {
            throw new IllegalArgumentException("An admin account has no meals");
        }
        return user;
    }

    /**
     * Translates a custom checked exception into a runtime one (value for Spring).
     */
    private RuntimeException failMeal(String message) {
        try {
            throw new InvalidMealException(message);
        } catch (InvalidMealException e) {
            return new IllegalArgumentException(e.getMessage(), e);
        }
    }

    private RuntimeException failAmount(String message) {
        try {
            throw new InvalidAmountException(message);
        } catch (InvalidAmountException e) {
            return new IllegalArgumentException(e.getMessage(), e);
        }
    }

    private MealResponse toResponse(MealEntity meal, UserEntity member) {
        return new MealResponse(meal.getId(), meal.getMemberId(),
                member == null ? "(deleted)" : member.getFullName(),
                member == null ? "" : member.getRoomNo(),
                meal.getMealDate(), meal.getBreakfast(), meal.getLunch(), meal.getDinner(),
                meal.total(), meal.getNote());
    }
}
