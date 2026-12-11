package com.smartmeal.model;

import com.smartmeal.interfaces.Reportable;
import com.smartmeal.util.MoneyUtils;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The month-end summary of a mess.
 *
 * <p>
 * SYLLABUS ----- Aggregation: the report <em>references</em> members by id
 * but does not own them. If a member leaves the mess tomorrow, this old report
 * still exists and is still valid - independent life cycles = aggregation.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Interfaces: implements {@link Reportable}, so the web UI
 * and the file exporter can treat it like any other report.
 * </p>
 */
public class MonthlyReport implements Reportable, Serializable {

    private static final long serialVersionUID = 1L;

    private final int year;
    private final int month;

    private int totalMeals;
    private Money totalDeposit = Money.zero();
    private Money totalBazar = Money.zero();
    private Money totalOtherExpense = Money.zero();
    private Money mealRate = Money.zero();

    /** AGGREGATION: member id -> due amount at report time. */
    private final Map<Long, Money> memberBalances = new LinkedHashMap<>();

    private final LocalDateTime generatedAt = LocalDateTime.now();

    public MonthlyReport(int year, int month) {
        this.year = year;
        this.month = month;
    }

    // ---------------- Reportable ----------------
    @Override
    public String getReportTitle() {
        return "Monthly Report - " + YearMonth.of(year, month).getMonth() + " " + year;
    }

    @Override
    public String getSuggestedFileName() {
        return String.format("meal-report-%d-%02d.txt", year, month);
    }

    @Override
    public String generateReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("=====================================================\n");
        sb.append("  SMART MEAL MANAGER - ").append(getReportTitle()).append('\n');
        sb.append("=====================================================\n");
        sb.append("Total meals        : ").append(totalMeals).append('\n');
        sb.append("Total deposits     : ").append(totalDeposit).append('\n');
        sb.append("Total bazar        : ").append(totalBazar).append('\n');
        sb.append("Other expenses     : ").append(totalOtherExpense).append('\n');
        sb.append("Total expense      : ").append(getTotalExpense()).append('\n');
        sb.append("Meal rate          : ").append(mealRate).append(" per meal\n");
        sb.append("Mess balance       : ").append(getMessBalance()).append('\n');
        sb.append("-----------------------------------------------------\n");
        sb.append("Member balances (positive = owes money):\n");
        memberBalances.forEach(
                (memberId, due) -> sb.append("  member ").append(memberId).append(" : ").append(due).append('\n'));
        sb.append("-----------------------------------------------------\n");
        sb.append("Generated at ").append(generatedAt).append('\n');
        return sb.toString();
    }

    // ---------------- Money maths ----------------
    public Money getTotalExpense() {
        return totalBazar.plus(totalOtherExpense);
    }

    /** Deposits - expenses. Negative means the mess spent more than it got. */
    public Money getMessBalance() {
        return totalDeposit.minus(getTotalExpense());
    }

    public Money getDueFor(Long memberId) {
        return memberBalances.getOrDefault(memberId, Money.zero());
    }

    public void putMemberBalance(Long memberId, Money due) {
        memberBalances.put(memberId, due);
    }

    public Map<Long, Money> getMemberBalances() {
        return new LinkedHashMap<>(memberBalances);
    }

    public String toSummaryLine() {
        return getReportTitle() + " | meals=" + totalMeals
                + " | rate=" + MoneyUtils.format(mealRate.getAmount())
                + " | expense=" + getTotalExpense()
                + " | mess balance=" + getMessBalance();
    }

    // ---------------- Getters / setters ----------------
    public int getYear() {
        return year;
    }

    public int getMonth() {
        return month;
    }

    public int getTotalMeals() {
        return totalMeals;
    }

    public void setTotalMeals(int totalMeals) {
        this.totalMeals = totalMeals;
    }

    public Money getTotalDeposit() {
        return totalDeposit;
    }

    public void setTotalDeposit(Money totalDeposit) {
        this.totalDeposit = totalDeposit;
    }

    public Money getTotalBazar() {
        return totalBazar;
    }

    public void setTotalBazar(Money totalBazar) {
        this.totalBazar = totalBazar;
    }

    public Money getTotalOtherExpense() {
        return totalOtherExpense;
    }

    public void setTotalOtherExpense(Money totalOtherExpense) {
        this.totalOtherExpense = totalOtherExpense;
    }

    public Money getMealRate() {
        return mealRate;
    }

    public void setMealRate(Money mealRate) {
        this.mealRate = mealRate;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    @Override
    public String toString() {
        return toSummaryLine();
    }
}
