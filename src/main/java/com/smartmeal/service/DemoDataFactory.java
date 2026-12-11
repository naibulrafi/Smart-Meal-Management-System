package com.smartmeal.service;

import com.smartmeal.exception.DuplicateUserException;
import com.smartmeal.exception.InvalidAmountException;
import com.smartmeal.exception.InvalidMealException;
import com.smartmeal.exception.UserNotFoundException;
import com.smartmeal.model.Admin;
import com.smartmeal.model.BazarRecord;
import com.smartmeal.model.Manager;
import com.smartmeal.model.Member;
import com.smartmeal.model.Money;
import com.smartmeal.model.Staff;
import com.smartmeal.model.User;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Creates a realistic, complete month of demo data (2 months back).
 *
 * <p>
 * Used by the console demo now, and later by the Spring Boot
 * {@code DataSeeder} so the web UI has something to show after startup.
 * </p>
 */
public final class DemoDataFactory {

    /** Login for the mess administrator. */
    public static final String ADMIN_PASSWORD = "admin123";
    /** Login for every demo member. */
    public static final String MEMBER_PASSWORD = "member123";

    private DemoDataFactory() {
    }

    /**
     * Fills the services with demo data.
     *
     * @return the username of the admin that was created
     */
    public static String seed(UserService users, MessAccount account)
            throws DuplicateUserException, UserNotFoundException, InvalidAmountException, InvalidMealException {

        Admin admin = UserService.newAdmin("admin", ADMIN_PASSWORD, "Mehedi Hasan", "01711000000",
                "CSE Hostel - Block B");
        users.addUser(admin);

        Manager manager = UserService.newManager("manager", MEMBER_PASSWORD, "Tanvir Ahmed", "01711000001", "A-101");
        users.addUser(manager);
        account.registerMember(manager);

        List<Member> plainMembers = List.of(
                UserService.newMember("rafi", MEMBER_PASSWORD, "Rafiul Islam", "01711000002", "A-102"),
                UserService.newMember("nusrat", MEMBER_PASSWORD, "Nusrat Jahan", "01711000003", "B-201"),
                UserService.newMember("sakib", MEMBER_PASSWORD, "Sakib Al Hasan", "01711000004", "B-202"),
                UserService.newMember("mim", MEMBER_PASSWORD, "Mim Akter", "01711000005", "C-301"));
        for (Member m : plainMembers) {
            users.addUser(m);
            m.setSupervisor(manager); // AGGREGATION: member -> manager
            account.registerMember(m);
        }

        User staff = UserService.newStaff("cook", MEMBER_PASSWORD, "Abdul Karim", "01711000009", "Head Cook");
        users.addUser(staff);

        // ---------------- Meals of the previous month ----------------
        YearMonth month = YearMonth.now().minusMonths(1);
        LocalDate start = month.atDay(1);
        int daysInMonth = month.lengthOfMonth();

        List<Member> allMembers = account.getMembers();
        for (int day = 1; day <= Math.min(daysInMonth, 20); day++) {
            LocalDate date = start.plusDays(day - 1);
            for (int i = 0; i < allMembers.size(); i++) {
                Member m = allMembers.get(i);
                // vary the pattern so the numbers are not all identical
                int b = (i + day) % 4 == 0 ? 0 : 1;
                int l = 1;
                int d = (i * day) % 5 == 0 ? 0 : 1;
                account.recordMeal(m.getId(), date, b, l, d);
            }
        }

        // ---------------- Deposits ----------------
        int depositDay = 5;
        for (int i = 0; i < allMembers.size(); i++) {
            Member m = allMembers.get(i);
            long amount = 3000 + i * 500L;
            account.addDeposit(m.getId(), start.plusDays(depositDay), Money.of(amount),
                    i % 2 == 0 ? "CASH" : "BKASH", "Monthly deposit");
        }

        // ---------------- Bazar and other expenses ----------------
        String[] markets = { "New Market", "Karwan Bazar", "Local Bazar" };
        long[] amounts = { 1500, 1200, 1800, 950 };
        for (int i = 0; i < amounts.length; i++) {
            BazarRecord bazar = account.addBazar(start.plusDays(i * 3), Money.of(amounts[i]),
                    markets[i % markets.length], "Groceries");
            bazar.addItem("Rice", Money.of(70), 10);
            bazar.addItem("Oil", Money.of(180), 2);
        }
        account.addOtherExpense(start.plusDays(2), Money.of(350), "Gas bill", "Titas Gas", "Monthly gas");
        account.addOtherExpense(start.plusDays(10), Money.of(600), "Cook salary", "Abdul Karim", "Kagina");

        // ---------------- Fill the current month a little ----------------
        LocalDate today = LocalDate.now();
        for (Member m : allMembers) {
            account.recordMeal(m.getId(), today.minusDays(1), 1, 1, 1);
        }

        return admin.getUsername();
    }

    /** Role of every created demo user, for the console output. */
    public static String describeDemoLogins() {
        return "admin" + ":" + ADMIN_PASSWORD + " (ADMIN),  manager/rafi/nusrat/sakib/mim:"
                + MEMBER_PASSWORD + " (MEMBER),  cook:" + MEMBER_PASSWORD + " (STAFF)";
    }
}
