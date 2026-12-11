package com.smartmeal.service;

import com.smartmeal.exception.InvalidAmountException;
import com.smartmeal.exception.InvalidMealException;
import com.smartmeal.exception.UserNotFoundException;
import com.smartmeal.model.BazarRecord;
import com.smartmeal.model.Deposit;
import com.smartmeal.model.MealRecord;
import com.smartmeal.model.Member;
import com.smartmeal.model.MonthlyReport;
import com.smartmeal.model.Money;
import com.smartmeal.model.OtherExpense;
import com.smartmeal.model.Transaction;
import com.smartmeal.model.TransactionType;
import com.smartmeal.util.MoneyUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The in-memory "mess book": members, daily meals, deposits and expenses.
 *
 * <p>
 * SYLLABUS ----- Association / Aggregation / Composition in one place:
 * </p>
 * <ul>
 * <li>{@link #users} <b>aggregates</b> members - the account references them
 * but does not create or destroy them.</li>
 * <li>{@link #meals} holds {@link MealRecord}s; each record is
 * <b>composed</b> of its member (owned by the member).</li>
 * <li>{@link #transactions} is a <b>polymorphic collection</b>: it stores
 * {@link Deposit}, {@link BazarRecord} and {@link OtherExpense} objects
 * behind the common type {@link Transaction}.</li>
 * </ul>
 *
 * <p>
 * All money is {@link Money} / {@link BigDecimal} - never {@code double}.
 * </p>
 */
public class MessAccount implements com.smartmeal.interfaces.MealManageable {

    private final UserService userService;

    /** AGGREGATION: the members of this mess (owned by UserService). */
    private final List<Member> members = new ArrayList<>();

    /**
     * COMPOSITION-ish: meal records belong to their member, but the book indexes
     * them.
     */
    private final List<MealRecord> meals = new ArrayList<>();

    /** POLYMORPHIC collection of all money movements. */
    private final List<Transaction> transactions = new ArrayList<>();

    private long nextMealId = 1;
    private long nextTransactionId = 1;

    public MessAccount(UserService userService) {
        this.userService = userService;
    }

    // ==================================================================
    // Member management
    // ==================================================================
    public void registerMember(Member member) {
        if (member != null && members.stream().noneMatch(m -> Objects.equals(m.getId(), member.getId()))) {
            members.add(member);
        }
    }

    public List<Member> getMembers() {
        return Collections.unmodifiableList(members);
    }

    public Optional<Member> findMember(Long memberId) {
        return members.stream().filter(m -> Objects.equals(m.getId(), memberId)).findFirst();
    }

    /**
     * @throws UserNotFoundException if the member does not exist
     */
    public Member requireMember(Long memberId) throws UserNotFoundException {
        return findMember(memberId).orElseThrow(() -> new UserNotFoundException("No member found with id " + memberId));
    }

    public boolean removeMember(Long memberId) {
        boolean removed = members.removeIf(m -> Objects.equals(m.getId(), memberId));
        if (removed) {
            meals.removeIf(r -> Objects.equals(r.getMember().getId(), memberId));
        }
        return removed;
    }

    // ==================================================================
    // Meals (implements MealManageable)
    // ==================================================================
    /**
     * Records or updates one day of meals for a member.
     *
     * <p>
     * SYLLABUS ----- try/catch/finally is used here (see the demo
     * {@code showTryCatchFinally()} in {@code ExceptionDemo}). The method
     * itself uses {@code throw} for business rule violations.
     * </p>
     *
     * @throws InvalidMealException  if the date is in the future
     * @throws UserNotFoundException if the member does not exist
     */
    @Override
    public MealRecord recordMeal(Long memberId, LocalDate date,
            int breakfast, int lunch, int dinner)
            throws InvalidMealException, UserNotFoundException {

        if (date == null) {
            throw new InvalidMealException("Meal date is required");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new InvalidMealException("You cannot record meals for a future date (" + date + ")");
        }
        if (breakfast < 0 || lunch < 0 || dinner < 0) {
            throw new InvalidMealException("Meal counts cannot be negative");
        }
        Member member = requireMember(memberId);

        Optional<MealRecord> existing = meals.stream()
                .filter(r -> Objects.equals(r.getMember().getId(), memberId) && r.getDate().equals(date))
                .findFirst();

        if (existing.isPresent()) {
            MealRecord record = existing.get();
            int before = record.getTotalMeals();
            record.setMeals(breakfast, lunch, dinner);
            member.getBalance().adjustMeals(record.getTotalMeals() - before);
            return record;
        }

        MealRecord record = new MealRecord(member, date, breakfast, lunch, dinner);
        record.setId(nextMealId++);
        meals.add(record);
        member.getBalance().addMeals(record.getTotalMeals());
        return record;
    }

    @Override
    public List<MealRecord> mealsOf(Long memberId) {
        return meals.stream()
                .filter(r -> Objects.equals(r.getMember().getId(), memberId))
                .sorted(Comparator.comparing(MealRecord::getDate).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public BigDecimal totalMealsOf(Long memberId, int year, int month) {
        return BigDecimal.valueOf(meals.stream()
                .filter(r -> Objects.equals(r.getMember().getId(), memberId))
                .filter(r -> r.getDate().getYear() == year && r.getDate().getMonthValue() == month)
                .mapToInt(MealRecord::getTotalMeals)
                .sum());
    }

    /** Total meals eaten by everybody in a month (the report's denominator). */
    public int totalMeals(int year, int month) {
        return meals.stream()
                .filter(r -> r.getDate().getYear() == year && r.getDate().getMonthValue() == month)
                .mapToInt(MealRecord::getTotalMeals)
                .sum();
    }

    /** All meal records of a month, for the admin's daily meal table. */
    public List<MealRecord> mealsInMonth(int year, int month) {
        return meals.stream()
                .filter(r -> r.getDate().getYear() == year && r.getDate().getMonthValue() == month)
                .sorted(Comparator.comparing(MealRecord::getDate))
                .collect(Collectors.toList());
    }

    // ==================================================================
    // Deposits and expenses
    // ==================================================================
    /** Records a deposit for a member and adds it to his running balance. */
    public Deposit addDeposit(Long memberId, LocalDate date, Money amount, String method, String note)
            throws UserNotFoundException, InvalidAmountException {
        Member member = requireMember(memberId);
        if (amount == null || !amount.isPositive()) {
            throw new InvalidAmountException("Deposit must be greater than zero");
        }
        member.addDeposit(amount); // updates the composition MemberBalance
        Deposit deposit = new Deposit(date, amount, note, member, method);
        deposit.setId(nextTransactionId++);
        transactions.add(deposit);
        return deposit;
    }

    public BazarRecord addBazar(LocalDate date, Money amount, String market, String note) {
        BazarRecord bazar = new BazarRecord(date, amount, note, market);
        bazar.setId(nextTransactionId++);
        transactions.add(bazar);
        return bazar;
    }

    public OtherExpense addOtherExpense(LocalDate date, Money amount, String category, String paidTo, String note) {
        OtherExpense expense = new OtherExpense(date, amount, note, category, paidTo);
        expense.setId(nextTransactionId++);
        transactions.add(expense);
        return expense;
    }

    // ==================================================================
    // Queries used by reports / UI
    // ==================================================================
    public List<Transaction> allTransactions() {
        List<Transaction> copy = new ArrayList<>(transactions);
        Collections.sort(copy); // newest first (Transaction implements Comparable)
        return copy;
    }

    public List<Transaction> transactionsInMonth(int year, int month) {
        return transactions.stream()
                .filter(t -> t.isInMonth(year, month))
                .sorted()
                .collect(Collectors.toList());
    }

    public List<Transaction> transactionsOfMember(Long memberId) {
        return transactions.stream()
                .filter(t -> t.belongsTo(memberId))
                .sorted()
                .collect(Collectors.toList());
    }

    public Money totalDeposits(int year, int month) {
        BigDecimal sum = transactions.stream()
                .filter(t -> t.getTransactionType() == TransactionType.DEPOSIT)
                .filter(t -> t.isInMonth(year, month))
                .map(t -> t.getAmount().getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return MoneyUtils.toMoney(sum);
    }

    public Money totalBazar(int year, int month) {
        BigDecimal sum = transactions.stream()
                .filter(t -> t.getTransactionType() == TransactionType.BAZAR)
                .filter(t -> t.isInMonth(year, month))
                .map(t -> t.getAmount().getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return MoneyUtils.toMoney(sum);
    }

    public Money totalOtherExpenses(int year, int month) {
        BigDecimal sum = transactions.stream()
                .filter(t -> t.getTransactionType() == TransactionType.OTHER_EXPENSE)
                .filter(t -> t.isInMonth(year, month))
                .map(t -> t.getAmount().getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return MoneyUtils.toMoney(sum);
    }

    public Money totalExpense(int year, int month) {
        return totalBazar(year, month).plus(totalOtherExpenses(year, month));
    }

    // ==================================================================
    // Reporting
    // ==================================================================
    /**
     * Builds the monthly report and applies the calculated meal rate to every
     * member's balance.
     *
     * <p>
     * SYLLABUS ----- Aggregation: the report keeps member ids, not member
     * objects.
     * </p>
     */
    public MonthlyReport generateMonthlyReport(int year, int month) {
        MonthlyReport report = new MonthlyReport(year, month);
        int totalMeals = totalMeals(year, month);
        report.setTotalMeals(totalMeals);
        report.setTotalDeposit(totalDeposits(year, month));
        report.setTotalBazar(totalBazar(year, month));
        report.setTotalOtherExpense(totalOtherExpenses(year, month));

        Money mealRate = MealCalculator.calculateMealRate(report.getTotalExpense(), totalMeals);
        report.setMealRate(mealRate);

        for (Member member : members) {
            member.applyMealRate(mealRate);
            report.putMemberBalance(member.getId(), member.getDueAmount());
        }
        return report;
    }

    public UserService getUserService() {
        return userService;
    }
}
