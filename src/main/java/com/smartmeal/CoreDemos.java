package com.smartmeal;

import com.smartmeal.exception.MealManagerException;
import com.smartmeal.model.Member;
import com.smartmeal.model.MonthlyReport;
import com.smartmeal.networking.MealSocketClient;
import com.smartmeal.networking.MealSocketServer;
import com.smartmeal.service.ConcurrencyDemo;
import com.smartmeal.service.DemoDataFactory;
import com.smartmeal.service.ExceptionDemo;
import com.smartmeal.service.MessAccount;
import com.smartmeal.service.ReportExporter;
import com.smartmeal.service.SnapshotService;
import com.smartmeal.service.UserService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;

/**
 * Runs the pure-Java demonstrations of Phases 1-3 in one go:
 * OOP model, exceptions, serialization, multithreading and sockets.
 *
 * <pre>
 *   mvn -q compile exec:java "-Dexec.mainClass=com.smartmeal.CoreDemos"
 * </pre>
 */
public final class CoreDemos {

    private CoreDemos() {
    }

    public static void main(String[] args) throws Exception {
        UserService users = new UserService();
        MessAccount account = new MessAccount(users);
        DemoDataFactory.seed(users, account);

        Member rafi = account.getMembers().stream()
                .filter(m -> m.getUsername().equals("rafi")).findFirst().orElseThrow();
        YearMonth month = YearMonth.now().minusMonths(1);

        header("PHASE 2 - EXCEPTION HANDLING");
        ExceptionDemo.run(account, rafi.getId());
        try {
            users.addUser(UserService.newMember("rafi", "x", "Clone", "0", "X"));
        } catch (MealManagerException e) {
            System.out.println("  duplicate user -> " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        header("PHASE 2 - OBJECT SERIALIZATION / DESERIALIZATION");
        Path dataDir = Path.of("data");
        Path snapshotFile = dataDir.resolve("mess-snapshot.ser");
        SnapshotService.MessSnapshot snapshot = SnapshotService.fromServices("CSE Hostel", users, account);
        SnapshotService.saveSnapshot(snapshotFile, snapshot);
        System.out.println("  written " + snapshotFile.toAbsolutePath()
                + " (" + Files.size(snapshotFile) + " bytes) -> " + SnapshotService.describe(snapshot));

        SnapshotService.MessSnapshot loaded = SnapshotService.loadSnapshot(snapshotFile);
        System.out.println("  read back " + SnapshotService.describe(loaded));
        System.out.println("  same transaction count: "
                + (loaded.transactions().size() == snapshot.transactions().size()));
        System.out.println("  first deserialized user: " + loaded.users().get(0));

        MonthlyReport report = account.generateMonthlyReport(month.getYear(), month.getMonthValue());
        Path reportFile = ReportExporter.export(report, dataDir.resolve("reports"));
        System.out.println("  monthly report exported to " + reportFile.toAbsolutePath());

        header("PHASE 3 - MULTITHREADING");
        ConcurrencyDemo.runThreadDemo(account, rafi.getId());
        ConcurrencyDemo.runRunnableDemo();
        ConcurrencyDemo.runExecutorDemo(account, month.getYear(), month.getMonthValue());
        long[] counters = ConcurrencyDemo.runSynchronizationDemo();
        System.out.println("  synchronized result is correct: " + (counters[1] == 10000));

        header("PHASE 3 - SOCKET / SERVERSOCKET");
        int port = 9292;
        MealSocketServer server = new MealSocketServer(port, account);
        server.start();
        try (MealSocketClient client = new MealSocketClient("localhost", port)) {
            System.out.println("  PING -> " + client.ping());
            System.out.println("  MEALRATE -> " + client.mealRate(month.toString()));
            System.out.println("  BALANCE rafi -> " + client.balance("rafi", month.toString()));
            System.out.println("  REPORT -> " + client.report(month.toString()));
            System.out.println("  unknown -> " + client.send("HELLO"));
        } finally {
            server.close();
        }
        System.out.println("  server log:");
        server.getLog().forEach(line -> System.out.println("     " + line));

        System.out.println();
        System.out.println("ALL CORE DEMOS (PHASES 1-3) FINISHED SUCCESSFULLY.");
    }

    private static void header(String title) {
        System.out.println();
        System.out.println("=========================================================");
        System.out.println(title);
        System.out.println("=========================================================");
    }
}
