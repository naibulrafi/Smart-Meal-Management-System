package com.smartmeal.service;

import com.smartmeal.dto.DashboardResponse;
import com.smartmeal.dto.MealResponse;
import com.smartmeal.dto.ReportResponse;
import com.smartmeal.dto.TransactionResponse;
import com.smartmeal.entity.TransactionEntity;
import com.smartmeal.entity.TransactionKind;
import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.model.Money;
import com.smartmeal.model.MonthlyReport;
import com.smartmeal.repository.TransactionRepository;
import com.smartmeal.repository.UserRepository;
import com.smartmeal.util.MoneyUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Builds the monthly report and the member dashboard.
 *
 * <p>
 * Note the reuse: the totals are computed with SQL aggregates from the
 * repositories, then handed to the pure-Java {@link MonthlyReport} domain class
 * for formatting. The domain class does not know about the database at all.
 * </p>
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private final UserRepository userRepository;
    private final MealAccountService accountService;
    private final TransactionRepository transactionRepository;

    public ReportService(UserRepository userRepository,
            MealAccountService accountService,
            TransactionRepository transactionRepository) {
        this.userRepository = userRepository;
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
    }

    // ------------------------------------------------------------------
    // Monthly report
    // ------------------------------------------------------------------
    public ReportResponse monthlyReport(String monthText, Long messOwnerId) {
        YearMonth month = MonthSupport.parse(monthText);
        int totalMeals = accountService.totalMealsInMonth(month, messOwnerId);
        BigDecimal totalDeposit = accountService.totalDeposit(month, messOwnerId);
        BigDecimal totalBazar = accountService.totalBazar(month, messOwnerId);
        BigDecimal totalOther = accountService.totalOtherExpense(month, messOwnerId);
        BigDecimal totalExpense = totalBazar.add(totalOther);
        BigDecimal mealRate = MealCalculator.calculateMealRate(MoneyUtils.toMoney(totalExpense), totalMeals)
                .getAmount();

        List<ReportResponse.MemberBalanceRow> rows = new ArrayList<>();
        for (UserEntity user : membersAndManagers(messOwnerId)) {
            int meals = accountService.mealsOfMemberInMonth(user.getId(), month);
            BigDecimal deposit = depositsOf(user.getId(), month);
            BigDecimal cost = MoneyUtils.toMoney(mealRate.multiply(BigDecimal.valueOf(meals))).getAmount();
            BigDecimal due = MoneyUtils.toMoney(cost.subtract(deposit)).getAmount();
            rows.add(new ReportResponse.MemberBalanceRow(user.getId(), user.getUsername(), user.getFullName(),
                    meals, MoneyUtils.toMoney(deposit).getAmount(), cost, due));
        }
        rows.sort(Comparator.comparing(ReportResponse.MemberBalanceRow::fullName,
                String.CASE_INSENSITIVE_ORDER));

        MonthlyReport domainReport = new MonthlyReport(month.getYear(), month.getMonthValue());
        domainReport.setTotalMeals(totalMeals);
        domainReport.setTotalDeposit(MoneyUtils.toMoney(totalDeposit));
        domainReport.setTotalBazar(MoneyUtils.toMoney(totalBazar));
        domainReport.setTotalOtherExpense(MoneyUtils.toMoney(totalOther));
        domainReport.setMealRate(MoneyUtils.toMoney(mealRate));

        return new ReportResponse(month.getYear(), month.getMonthValue(),
                "Monthly Report - " + month.getMonth() + " " + month.getYear(),
                totalMeals,
                MoneyUtils.toMoney(totalDeposit).getAmount(),
                MoneyUtils.toMoney(totalBazar).getAmount(),
                MoneyUtils.toMoney(totalOther).getAmount(),
                MoneyUtils.toMoney(totalExpense).getAmount(),
                MoneyUtils.toMoney(mealRate).getAmount(),
                MoneyUtils.toMoney(totalDeposit.subtract(totalExpense)).getAmount(),
                rows,
                LocalDateTime.now());
    }

    /** The same report rendered as plain text, ready to be saved to a file. */
    public String monthlyReportText(String monthText, Long messOwnerId) {
        YearMonth month = MonthSupport.parse(monthText);
        ReportResponse report = monthlyReport(monthText, messOwnerId);

        MonthlyReport domainReport = new MonthlyReport(month.getYear(), month.getMonthValue());
        domainReport.setTotalMeals(report.totalMeals());
        domainReport.setTotalDeposit(new Money(report.totalDeposit()));
        domainReport.setTotalBazar(new Money(report.totalBazar()));
        domainReport.setTotalOtherExpense(new Money(report.totalOtherExpense()));
        domainReport.setMealRate(new Money(report.mealRate()));
        for (ReportResponse.MemberBalanceRow row : report.members()) {
            domainReport.putMemberBalance(row.memberId(), new Money(row.due()));
        }
        return domainReport.generateReport();
    }

    // ------------------------------------------------------------------
    // Member dashboard
    // ------------------------------------------------------------------
    public DashboardResponse dashboard(Long memberId, String monthText) {
        YearMonth month = MonthSupport.parse(monthText);
        UserEntity member = userRepository.findById(memberId)
                .orElseThrow(() -> new IllegalArgumentException("No member with id " + memberId));
        if (member.getRole() == UserRole.ADMIN) {
            throw new IllegalArgumentException("Admins do not have a member dashboard");
        }

        Long messOwnerId = member.getMessOwnerId();
        int meals = accountService.mealsOfMemberInMonth(memberId, month);
        BigDecimal deposit = depositsOf(memberId, month);
        BigDecimal rate = accountService.currentMealRate(month, messOwnerId);
        BigDecimal cost = MoneyUtils.toMoney(rate.multiply(BigDecimal.valueOf(meals))).getAmount();
        BigDecimal due = MoneyUtils.toMoney(cost.subtract(deposit)).getAmount();

        List<MealResponse> recentMeals = accountService.listMeals(month.toString(), memberId, messOwnerId);
        List<TransactionResponse> recentTransactions = new ArrayList<>();
        for (TransactionEntity tx : accountService.transactionsOfMember(memberId)) {
            recentTransactions.add(toTransactionResponse(tx, member.getFullName()));
        }

        return new DashboardResponse(memberId, member.getFullName(), member.getRoomNo(),
                month.getYear(), month.getMonthValue(),
                MoneyUtils.toMoney(rate).getAmount(), meals,
                MoneyUtils.toMoney(deposit).getAmount(), cost, due,
                BigDecimal.valueOf(accountService.totalMealsInMonth(month, messOwnerId)),
                MoneyUtils.toMoney(accountService.totalExpense(month, messOwnerId)).getAmount(),
                recentMeals, recentTransactions, LocalDateTime.now());
    }

    // ------------------------------------------------------------------
    // Transaction history
    // ------------------------------------------------------------------
    public List<TransactionResponse> transactions(String monthText, Long memberId, Long messOwnerId) {
        YearMonth month = MonthSupport.parse(monthText);
        List<TransactionEntity> source = memberId == null
                ? accountService.transactionsInMonth(month, messOwnerId)
                : accountService.transactionsOfMember(memberId);
        List<TransactionResponse> result = new ArrayList<>();
        for (TransactionEntity tx : source) {
            String name = tx.getMemberId() == null ? null
                    : userRepository.findById(tx.getMemberId()).map(UserEntity::getFullName).orElse("(deleted)");
            result.add(toTransactionResponse(tx, name));
        }
        return result;
    }

    public TransactionResponse toTransactionResponse(TransactionEntity tx, String memberName) {
        boolean credit = tx.getKind() == TransactionKind.DEPOSIT;
        String description = switch (tx.getKind()) {
            case DEPOSIT -> "Deposit from " + (memberName == null ? "member" : memberName)
                    + (tx.getPaymentMethod() == null ? "" : " via " + tx.getPaymentMethod());
            case BAZAR -> "Bazar purchase" + (tx.getCounterparty() == null ? "" : " at " + tx.getCounterparty());
            case OTHER_EXPENSE -> "Expense: " + (tx.getCategory() == null ? "general" : tx.getCategory())
                    + (tx.getCounterparty() == null ? "" : " paid to " + tx.getCounterparty());
        };
        return new TransactionResponse(tx.getId(), tx.getTxDate(), tx.getKind().name(),
                description, tx.getAmount(), tx.getMemberId(), memberName, credit);
    }

    // ------------------------------------------------------------------
    // Small helpers
    // ------------------------------------------------------------------
    /** Members plus managers of ONE mess - the users that eat meals there. */
    private List<UserEntity> membersAndManagers(Long messOwnerId) {
        List<UserEntity> result = new ArrayList<>(
                userRepository.findByMessOwnerIdAndRoleOrderByFullNameAsc(messOwnerId, UserRole.MEMBER));
        result.addAll(userRepository.findByMessOwnerIdAndRoleOrderByFullNameAsc(messOwnerId, UserRole.MANAGER));
        return result;
    }

    /** Deposits of one member in one month. */
    private BigDecimal depositsOf(Long memberId, YearMonth month) {
        return transactionRepository.sumByKindAndMemberBetween(TransactionKind.DEPOSIT, memberId,
                month.atDay(1), month.atEndOfMonth());
    }
}
