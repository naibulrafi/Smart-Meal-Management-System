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
    public MealResponse saveMeal(MealRequest request) {
        validateMealDate(request.date());
        if (request.breakfast() < 0 || request.lunch() < 0 || request.dinner() < 0) {
            throw failMeal("Meal counts cannot be negative");
        }
        UserEntity member = requireMember(request.memberId());

        MealEntity meal = mealRepository.findByMemberIdAndMealDate(request.memberId(), request.date())
                .orElseGet(() -> new MealEntity(request.memberId(), request.date(), 0, 0, 0, request.note()));
        meal.setBreakfast(request.breakfast());
        meal.setLunch(request.lunch());
        meal.setDinner(request.dinner());
        meal.setNote(request.note());
        return toResponse(mealRepository.save(meal), member);
    }

    /** Removes a meal row. */
    public void deleteMeal(Long mealId) {
        mealRepository.deleteById(mealId);
    }

    /** Removes every meal row of one member (used by the hard member delete). */
    public int deleteMealsOfMember(Long memberId) {
        return mealRepository.deleteByMemberId(memberId);
    }

    @Transactional(readOnly = true)
    public List<MealResponse> listMeals(String month, Long memberId) {
        YearMonth ym = MonthSupport.parse(month);
        List<MealResponse> result = new ArrayList<>();
        for (MealEntity meal : mealRepository.findByMealDateBetweenOrderByMealDateAscMemberIdAsc(
                ym.atDay(1), ym.atEndOfMonth())) {
            if (memberId != null && !memberId.equals(meal.getMemberId())) {
                continue;
            }
            UserEntity user = userRepository.findById(meal.getMemberId()).orElse(null);
            result.add(toResponse(meal, user));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<MealResponse> todayMeals() {
        LocalDate today = LocalDate.now();
        // one row per member per day: record breakfast+lunch+dinner in a single save
        // (saveMeal replaces the day), because Recalculate Summary sums the rows
        return mealRepository.findByMealDateBetweenOrderByMealDateAscMemberIdAsc(today, today).stream()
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
    public int totalMealsInMonth(YearMonth month) {
        return (int) mealRepository.sumMealsBetween(month.atDay(1), month.atEndOfMonth());
    }

    // ==================================================================
    // Money: deposits and expenses
    // ==================================================================
    /** Records a deposit from a member. */
    public TransactionEntity addDeposit(Long memberId, LocalDate date, BigDecimal amount,
            String paymentMethod, String note) {
        requireMember(memberId);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw failAmount("Deposit must be greater than zero");
        }
        TransactionEntity tx = new TransactionEntity(TransactionKind.DEPOSIT, date, amount);
        tx.setMemberId(memberId);
        tx.setPaymentMethod(paymentMethod);
        tx.setNote(note);
        return transactionRepository.save(tx);
    }

    /** Records a bazar purchase or another expense. */
    public TransactionEntity addExpense(ExpenseRequest request) {
        TransactionKind kind = "BAZAR".equalsIgnoreCase(request.kind())
                ? TransactionKind.BAZAR
                : TransactionKind.OTHER_EXPENSE;
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw failAmount("Expense must be greater than zero");
        }
        TransactionEntity tx = new TransactionEntity(kind, request.date(), request.amount());
        tx.setCategory(request.category());
        tx.setCounterparty(request.marketOrVendor());
        tx.setNote(request.note());
        return transactionRepository.save(tx);
    }

    public void deleteTransaction(Long id) {
        transactionRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<TransactionEntity> transactionsInMonth(YearMonth month) {
        return transactionRepository.findByTxDateBetweenOrderByTxDateDescIdDesc(
                month.atDay(1), month.atEndOfMonth());
    }

    @Transactional(readOnly = true)
    public List<TransactionEntity> transactionsOfMember(Long memberId) {
        return transactionRepository.findByMemberIdOrderByTxDateDescIdDesc(memberId);
    }

    // ==================================================================
    // Rate and balances
    // ==================================================================
    public BigDecimal totalDeposit(YearMonth month) {
        return transactionRepository.sumByKindBetween(TransactionKind.DEPOSIT, month.atDay(1), month.atEndOfMonth());
    }

    public BigDecimal totalBazar(YearMonth month) {
        return transactionRepository.sumByKindBetween(TransactionKind.BAZAR, month.atDay(1), month.atEndOfMonth());
    }

    public BigDecimal totalOtherExpense(YearMonth month) {
        return transactionRepository.sumByKindBetween(TransactionKind.OTHER_EXPENSE, month.atDay(1),
                month.atEndOfMonth());
    }

    public BigDecimal totalExpense(YearMonth month) {
        return totalBazar(month).add(totalOtherExpense(month));
    }

    /**
     * mealRate = total expense / total meals (delegates to the pure Java
     * calculator).
     */
    public BigDecimal currentMealRate(YearMonth month) {
        return MealCalculator.calculateMealRate(MoneyUtils.toMoney(totalExpense(month)),
                totalMealsInMonth(month)).getAmount();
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
