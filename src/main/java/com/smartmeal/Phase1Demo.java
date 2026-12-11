package com.smartmeal;

import com.smartmeal.model.BazarRecord;
import com.smartmeal.model.Manager;
import com.smartmeal.model.MealRecord;
import com.smartmeal.model.Member;
import com.smartmeal.model.MonthlyReport;
import com.smartmeal.model.OtherExpense;
import com.smartmeal.model.Transaction;
import com.smartmeal.model.User;
import com.smartmeal.service.DemoDataFactory;
import com.smartmeal.service.MessAccount;
import com.smartmeal.service.UserService;

import java.time.YearMonth;
import java.util.List;

/**
 * Phase 1 console demo - proves the object model works without a database,
 * a Spring context or a GUI.
 *
 * <p>
 * Run it from VS Code with the "Run Phase 1 Demo" launch configuration, or
 * from the terminal:
 * </p>
 * 
 * <pre>
 *   mvn -q compile exec:java "-Dexec.mainClass=com.smartmeal.Phase1Demo"
 * </pre>
 *
 * <p>
 * Look for these OOP behaviours in the output:
 * </p>
 * <ol>
 * <li>Polymorphic array / dynamic dispatch: one loop, four different
 * roles.</li>
 * <li>toString / equals / hashCode.</li>
 * <li>Association, aggregation, composition.</li>
 * <li>Meal rate and balances calculated with BigDecimal.</li>
 * </ol>
 */
public final class Phase1Demo {

    private Phase1Demo() {
    }

    public static void main(String[] args) throws Exception {
        System.out.println("#########################################################");
        System.out.println("#  SMART MEAL MANAGER - PHASE 1 OOP DEMONSTRATION       #");
        System.out.println("#########################################################");

        UserService users = new UserService();
        MessAccount account = new MessAccount(users);
        DemoDataFactory.seed(users, account);

        section("1) POLYMORPHIC ARRAY (User[] holds 4 different subclasses)");
        User[] everyone = users.allUsers().toArray(new User[0]);
        for (User u : everyone) {
            System.out.printf("   %-9s | %-38s | canManageMeals=%s%n",
                    u.getRoleName(), u.getDashboardTitle(), u.canManageMeals());
        }

        section("2) JAVA OBJECT CLASS - toString / equals / hashCode");
        User rafi = users.findByUsername("rafi").orElseThrow();
        User rafiTwin = users.findByUsername("RAFI").orElseThrow();
        System.out.println("   toString admin   : " + users.findByUsername("admin").orElseThrow());
        System.out.println("   rafi equals 'RAFI' (same object)   : " + rafi.equals(rafiTwin));
        System.out.println(
                "   rafi.equals(admin)                 : " + rafi.equals(users.findByUsername("admin").orElseThrow()));
        System.out.println("   rafi.hashCode()                    : " + rafi.hashCode());

        section("3) MULTILEVEL INHERITANCE + super keyword");
        Manager manager = (Manager) users.findByUsername("manager").orElseThrow();
        System.out.println("   manager is a User?    " + (manager instanceof User));
        System.out.println("   manager is a Member?  " + (manager instanceof Member));
        System.out.println("   manager role / title  : " + manager.getRoleName() + " / " + manager.getDashboardTitle());

        section("4) AGGREGATION (Member -> Manager) and COMPOSITION (Member -> MemberBalance)");
        for (Member m : account.getMembers()) {
            System.out.printf("   %-7s supervised by %-7s | balance object owned by member: %s%n",
                    m.getUsername(),
                    m.getSupervisor() == null ? "none" : m.getSupervisor().getUsername(),
                    m.getBalance().getClass().getSimpleName());
        }

        section("5) POLYMORPHIC LIST<Transaction> (Deposit, BazarRecord, OtherExpense)");
        List<Transaction> transactions = account.allTransactions();
        transactions.stream().limit(6)
                .forEach(t -> System.out.println("   " + t.getTransactionType() + " | " + t.describe()));
        System.out.println("   ... " + transactions.size() + " transactions in total");

        section("6) MEAL RATE + BALANCES (BigDecimal)");
        YearMonth month = YearMonth.now().minusMonths(1);
        MonthlyReport report = account.generateMonthlyReport(month.getYear(), month.getMonthValue());
        System.out.println(report.generateReport());

        section("7) COMPOSITION - BazarRecord owns its BazarItem list");
        BazarRecord firstBazar = transactions.stream()
                .filter(t -> t instanceof BazarRecord)
                .map(t -> (BazarRecord) t)
                .findFirst()
                .orElseThrow();
        firstBazar.getItems().forEach(item -> System.out.println("   " + item));

        section("8) POLYMORPHISM at the method level (overloaded setMeals / addItem)");
        Member mim = account.getMembers().stream()
                .filter(m -> m.getUsername().equals("mim")).findFirst().orElseThrow();
        MealRecord record = account.mealsOf(mim.getId()).get(0);
        record.setMeals(1); // overload 1: full day count
        System.out.println("   setMeals(1)      -> " + record);
        record.setMeals(0, 1, 0); // overload 2: individual meals
        System.out.println("   setMeals(0,1,0)  -> " + record);

        section("9) REPORTABLE interface - same method, different report");
        System.out.println("   " + report.getReportTitle() + " -> file " + report.getSuggestedFileName());

        System.out.println();
        System.out.println("PHASE 1 DEMO FINISHED SUCCESSFULLY.");
        System.out.println("Demo logins: " + DemoDataFactory.describeDemoLogins());
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("---------------------------------------------------------");
        System.out.println(title);
        System.out.println("---------------------------------------------------------");
    }
}
