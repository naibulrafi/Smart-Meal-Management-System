package com.smartmeal.service;

import com.smartmeal.model.Money;
import com.smartmeal.model.MonthlyReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Serialization, report export and threading/socket round-trips. */
class SerializationAndConcurrencyTest {

    private MessAccount seeded() throws Exception {
        UserService users = new UserService();
        MessAccount account = new MessAccount(users);
        DemoDataFactory.seed(users, account);
        return account;
    }

    // ------------------------- serialization -------------------------
    @Test
    @DisplayName("objects survive a writeObject/readObject round trip")
    void serializeRoundTrip(@TempDir Path temp) throws Exception {
        UserService users = new UserService();
        MessAccount account = new MessAccount(users);
        DemoDataFactory.seed(users, account);

        SnapshotService.MessSnapshot snapshot = SnapshotService.fromServices("Test Mess", users, account);
        Path file = temp.resolve("snapshot.ser");
        SnapshotService.saveSnapshot(file, snapshot);
        assertTrue(Files.exists(file));

        SnapshotService.MessSnapshot loaded = SnapshotService.loadSnapshot(file);
        assertEquals("Test Mess", loaded.messName());
        assertEquals(snapshot.users().size(), loaded.users().size());
        assertEquals(snapshot.transactions().size(), loaded.transactions().size());
        // the deserialized objects still behave correctly (methods work after reading)
        assertEquals(snapshot.users().get(0).getRoleName(), loaded.users().get(0).getRoleName());
        assertTrue(loaded.transactions().get(0).describe().length() > 0);
    }

    @Test
    @DisplayName("Money itself is serializable")
    void moneySerializable(@TempDir Path temp) throws Exception {
        Path file = temp.resolve("money.ser");
        try (var out = new java.io.ObjectOutputStream(Files.newOutputStream(file))) {
            out.writeObject(Money.of("123.45"));
        }
        try (var in = new java.io.ObjectInputStream(Files.newInputStream(file))) {
            Object object = in.readObject();
            assertEquals(Money.of("123.45"), object);
        }
    }

    @Test
    @DisplayName("report exporter writes a readable text file")
    void reportExport(@TempDir Path temp) throws Exception {
        MessAccount account = seeded();
        YearMonth month = YearMonth.now().minusMonths(1);
        MonthlyReport report = account.generateMonthlyReport(month.getYear(), month.getMonthValue());
        Path file = ReportExporter.export(report, temp);
        assertTrue(Files.exists(file));
        String text = Files.readString(file);
        assertTrue(text.contains("SMART MEAL MANAGER"));
        assertTrue(text.contains("Meal rate"));
    }

    // ------------------------- concurrency -------------------------
    @Test
    @DisplayName("synchronized counter is always correct")
    void synchronizedCounter() throws Exception {
        long[] counters = ConcurrencyDemo.runSynchronizationDemo();
        assertEquals(10000, counters[1], "synchronized counter must be exact");
        assertTrue(counters[0] <= 10000);
    }

    @Test
    @DisplayName("ExecutorService returns one result per job")
    void executorService() throws Exception {
        MessAccount account = seeded();
        YearMonth month = YearMonth.now().minusMonths(1);
        List<String> results = ConcurrencyDemo.runExecutorDemo(account, month.getYear(), month.getMonthValue());
        assertEquals(3, results.size());
        assertTrue(results.stream().allMatch(r -> r.startsWith("job-")));
    }

    // ------------------------- sockets -------------------------
    @Test
    @DisplayName("real client-server conversation over a ServerSocket")
    void socketRoundTrip() throws Exception {
        MessAccount account = seeded();
        int port = 9381;
        try (com.smartmeal.networking.MealSocketServer server = new com.smartmeal.networking.MealSocketServer(port,
                account)) {
            server.start();
            YearMonth month = YearMonth.now().minusMonths(1);
            try (com.smartmeal.networking.MealSocketClient client = new com.smartmeal.networking.MealSocketClient(
                    "localhost", port)) {
                assertTrue(client.ping().startsWith("OK PONG"));

                String rate = client.mealRate(month.toString());
                assertTrue(rate.startsWith("OK"), "meal rate reply: " + rate);

                String balance = client.balance("rafi", month.toString());
                assertTrue(balance.startsWith("OK"), "balance reply: " + balance);

                String unknown = client.send("NOPE");
                assertTrue(unknown.startsWith("ERR"));
            }
            assertEquals(1, server.getServedClients());
        }
    }

    @Test
    @DisplayName("two clients are served at the same time by the thread pool")
    void concurrentClients() throws Exception {
        MessAccount account = seeded();
        int port = 9382;
        try (com.smartmeal.networking.MealSocketServer server = new com.smartmeal.networking.MealSocketServer(port,
                account)) {
            server.start();
            String[] replies = new String[2];
            Thread a = new Thread(() -> {
                try (var c = new com.smartmeal.networking.MealSocketClient("localhost", port)) {
                    replies[0] = c.ping();
                } catch (Exception e) {
                    replies[0] = "ERR " + e.getMessage();
                }
            });
            Thread b = new Thread(() -> {
                try (var c = new com.smartmeal.networking.MealSocketClient("localhost", port)) {
                    replies[1] = c.ping();
                } catch (Exception e) {
                    replies[1] = "ERR " + e.getMessage();
                }
            });
            a.start();
            b.start();
            a.join();
            b.join();
            assertEquals("OK PONG", replies[0]);
            assertEquals("OK PONG", replies[1]);
            assertEquals(2, server.getServedClients());
        }
    }
}
