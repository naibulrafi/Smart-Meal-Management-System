package com.smartmeal.service;

import com.smartmeal.exception.InvalidAmountException;
import com.smartmeal.exception.InvalidMealException;
import com.smartmeal.exception.UserNotFoundException;
import com.smartmeal.interfaces.MealManageable;
import com.smartmeal.interfaces.Reportable;
import com.smartmeal.model.BazarRecord;
import com.smartmeal.model.Deposit;
import com.smartmeal.model.MealRecord;
import com.smartmeal.model.Member;
import com.smartmeal.model.Money;
import com.smartmeal.model.MonthlyReport;
import com.smartmeal.model.OtherExpense;
import com.smartmeal.model.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Integration-style tests for the in-memory mess book. */
class MessAccountTest {

    private UserService users;
    private MessAccount account;
    private Member rafi;
    private Member mim;

    @BeforeEach
    void setUp() throws Exception {
        users = new UserService();
        account = new MessAccount(users);
        rafi = UserService.newMember("rafi", "p", "Rafi", "1", "A-1");
        mim = UserService.newMember("mim", "p", "Mim", "2", "A-2");
        users.addUser(rafi);
        users.addUser(mim);
        account.registerMember(rafi);
        account.registerMember(mim);
    }

    @Test
    @DisplayName("MessAccount implements the MealManageable interface")
    void implementsMealManageable() {
        assertTrue(account instanceof MealManageable);
    }

    @Test
    @DisplayName("recording meals updates the member's running total")
    void recordMealAddsTotals() throws Exception {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        account.recordMeal(rafi.getId(), yesterday, 1, 1, 1);
        assertEquals(3, rafi.getBalance().getTotalMeals());

        // re-recording the same day REPLACES the values (no double counting)
        account.recordMeal(rafi.getId(), yesterday, 1, 0, 1);
        assertEquals(2, rafi.getBalance().getTotalMeals());
        assertEquals(1, account.mealsOf(rafi.getId()).size());
    }

    @Test
    @DisplayName("future meals are rejected with InvalidMealException")
    void futureMealRejected() {
        assertThrows(InvalidMealException.class,
                () -> account.recordMeal(rafi.getId(), LocalDate.now().plusDays(1), 1, 1, 1));
    }

    @Test
    @DisplayName("negative meal counts are rejected")
    void negativeMealsRejected() {
        assertThrows(InvalidMealException.class,
                () -> account.recordMeal(rafi.getId(), LocalDate.now(), -1, 0, 0));
    }

    @Test
    @DisplayName("unknown member -> UserNotFoundException")
    void unknownMember() {
        assertThrows(UserNotFoundException.class,
                () -> account.recordMeal(999L, LocalDate.now(), 1, 1, 1));
    }

    @Test
    @DisplayName("deposits are validated and feed the member balance")
    void deposit() throws Exception {
        account.addDeposit(rafi.getId(), LocalDate.now(), Money.of(1000), "BKASH", "monthly");
        assertEquals(Money.of(1000), rafi.getBalance().getTotalDeposit());
        assertThrows(InvalidAmountException.class,
                () -> account.addDeposit(rafi.getId(), LocalDate.now(), Money.zero(), "CASH", ""));
    }

    @Test
    @DisplayName("all transaction subtypes live in one polymorphic list")
    void polymorphicTransactions() throws Exception {
        account.addDeposit(rafi.getId(), LocalDate.now(), Money.of(1000), "CASH", "");
        account.addBazar(LocalDate.now(), Money.of(500), "New Market", "");
        account.addOtherExpense(LocalDate.now(), Money.of(100), "Gas", "Titas", "");

        List<Transaction> all = account.allTransactions();
        assertEquals(3, all.size());
        long deposits = all.stream().filter(t -> t instanceof Deposit).count();
        long bazar = all.stream().filter(t -> t instanceof BazarRecord).count();
        long other = all.stream().filter(t -> t instanceof OtherExpense).count();
        assertEquals(1, deposits);
        assertEquals(1, bazar);
        assertEquals(1, other);
        // dynamic dispatch: every describe() comes from a different subclass
        assertTrue(all.stream().anyMatch(t -> t.describe().startsWith("Deposit of")));
        assertTrue(all.stream().anyMatch(t -> t.describe().startsWith("Bazar of")));
        assertTrue(all.stream().anyMatch(t -> t.describe().startsWith("Expense of")));
    }

    @Test
    @DisplayName("monthly report calculates meals, rate and balances")
    void monthlyReport() throws Exception {
        YearMonth month = YearMonth.now().minusMonths(1);
        LocalDate day = month.atDay(1);

        // rafi: 10 meals, deposit 250 ; mim: 30 meals, deposit 1000
        for (int i = 0; i < 10; i++) {
            account.recordMeal(rafi.getId(), day.plusDays(i), 1, 0, 0);
        }
        for (int i = 0; i < 10; i++) {
            account.recordMeal(mim.getId(), day.plusDays(i), 1, 1, 1);
        }
        account.addDeposit(rafi.getId(), day, Money.of(250), "CASH", "");
        account.addDeposit(mim.getId(), day, Money.of(1000), "CASH", "");

        // total expense 1600 / 40 meals = 40 per meal
        account.addBazar(day, Money.of(1500), "Market", "");
        account.addOtherExpense(day, Money.of(100), "Gas", "Titas", "");

        MonthlyReport report = account.generateMonthlyReport(month.getYear(), month.getMonthValue());
        assertEquals(40, report.getTotalMeals());
        assertEquals(Money.of(1600), report.getTotalExpense());
        assertEquals(Money.of(1250), report.getTotalDeposit());

        // rafi: 10*40 = 400 cost - 250 deposit = 150 due
        assertEquals(Money.of(150), report.getDueFor(rafi.getId()));
        // mim: 30*40 = 1200 - 1000 = 200 due
        assertEquals(Money.of(200), report.getDueFor(mim.getId()));
        // the report is also a Reportable
        assertTrue(report instanceof Reportable);
        assertTrue(report.generateReport().contains("Meal rate"));
    }

    @Test
    @DisplayName("removing a member also removes that member's meal records")
    void removeMember() throws Exception {
        account.recordMeal(rafi.getId(), LocalDate.now(), 1, 1, 1);
        assertTrue(account.removeMember(rafi.getId()));
        assertTrue(account.mealsOf(rafi.getId()).isEmpty());
        assertEquals(1, account.getMembers().size());
    }

    @Test
    @DisplayName("overloaded setMeals(int) and setMeals(int,int,int)")
    void overloadedSetMeals() {
        MealRecord record = new MealRecord(rafi, LocalDate.now());
        record.setMeals(1);
        assertEquals(3, record.getTotalMeals());
        record.setMeals(1, 0, 1);
        assertEquals(2, record.getTotalMeals());
    }

    @Test
    @DisplayName("BazarRecord composition: item list is read-only")
    void bazarComposition() throws Exception {
        BazarRecord bazar = account.addBazar(LocalDate.now(), Money.of(700), "Market", "");
        bazar.addItem("Rice", Money.of(70), 10);
        bazar.addItem("Oil", Money.of(180)); // single item overload
        assertEquals(2, bazar.getItems().size());
        assertEquals(Money.of(700), bazar.getItems().get(0).getLineTotal());
        assertThrows(UnsupportedOperationException.class, () -> bazar.getItems().clear());
    }
}
