package com.smartmeal.service;

import com.smartmeal.model.BazarRecord;
import com.smartmeal.model.Money;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Multithreading demonstrations called from the console demos and the tests.
 *
 * <p>
 * SYLLABUS ----- Multithreaded Programming (Final):
 * </p>
 * <ol>
 * <li><b>Thread</b> - a class extending {@code Thread}
 * ({@code MealWriterThread}).</li>
 * <li><b>Runnable</b> - a lambda passed to {@code new Thread(runnable)}.</li>
 * <li><b>ExecutorService</b> - a thread pool that runs many tasks and returns
 * {@code Future} results.</li>
 * <li><b>Synchronization</b> - a shared counter that is race-free only when
 * the increment happens inside a {@code synchronized} block.</li>
 * </ol>
 */
public final class ConcurrencyDemo {

    private ConcurrencyDemo() {
    }

    /** A task that extends Thread - the older but still valid style. */
    public static final class MealWriterThread extends Thread {

        private final MessAccount account;
        private final Long memberId;
        private final LocalDate date;
        private final int meals;

        public MealWriterThread(MessAccount account, Long memberId, LocalDate date, int meals) {
            super("meal-writer-" + memberId); // thread name helps in logs
            this.account = account;
            this.memberId = memberId;
            this.date = date;
            this.meals = meals;
        }

        /** Called by start() in a NEW thread - never call run() directly. */
        @Override
        public void run() {
            try {
                account.recordMeal(memberId, date, meals, meals, meals);
                System.out.println("[" + getName() + "] recorded " + meals + " meals for member " + memberId);
            } catch (Exception e) {
                System.out.println("[" + getName() + "] failed: " + e.getMessage());
            }
        }
    }

    /** 1) Two Thread subclasses record meals at the same time. */
    public static void runThreadDemo(MessAccount account, Long memberId) {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        System.out.println("1) Thread objects:");
        MealWriterThread t1 = new MealWriterThread(account, memberId, yesterday, 1);
        MealWriterThread t2 = new MealWriterThread(account, memberId, yesterday.minusDays(1), 1);
        t1.start(); // start() = new thread
        t2.start();
        try {
            t1.join(); // wait until both threads are finished
            t2.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // restore the interrupt flag
        }
    }

    /** 2) Runnable + lambda, running in the main thread's order via join(). */
    public static void runRunnableDemo() {
        System.out.println("2) Runnable:");
        List<String> order = Collections.synchronizedList(new ArrayList<>());
        Runnable task = () -> order.add("worker thread finished at " + System.currentTimeMillis());
        Thread worker = new Thread(task, "runnable-worker");
        worker.start();
        try {
            worker.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        order.forEach(line -> System.out.println("   " + line));
        System.out.println("   main thread is still alive: " + Thread.currentThread().getName());
    }

    /**
     * 3) ExecutorService: run 3 report calculations in parallel and collect
     * results.
     */
    public static List<String> runExecutorDemo(MessAccount account, int year, int month) {
        System.out.println("3) ExecutorService:");
        List<String> results = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            List<Callable<String>> jobs = new ArrayList<>();
            jobs.add(() -> "job-1 " + account.generateMonthlyReport(year, month).toSummaryLine());
            jobs.add(() -> "job-2 total meals = " + account.totalMeals(year, month));
            jobs.add(() -> "job-3 total expense = " + account.totalExpense(year, month));
            for (Future<String> future : pool.invokeAll(jobs)) {
                results.add(future.get());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            results.add("interrupted");
        } catch (Exception e) {
            results.add("error: " + e.getMessage());
        } finally {
            pool.shutdown(); // always shut the pool down
        }
        results.forEach(line -> System.out.println("   " + line));
        return results;
    }

    /**
     * 4) Synchronization: 4 threads add 2500 to one counter -> always 10000.
     * The number of {@code synchronized} increments is compared with an
     * unsynchronized
     * counter so you can SEE the race condition.
     */
    public static long[] runSynchronizationDemo() throws InterruptedException {
        System.out.println("4) Synchronization (race condition vs synchronized):");
        final int threads = 4;
        final int increments = 2500;

        Counter unsafe = new Counter(false);
        Counter safe = new Counter(true);

        List<Thread> workers = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Thread t = new Thread(() -> {
                for (int j = 0; j < increments; j++) {
                    unsafe.increment();
                    safe.increment();
                }
            });
            workers.add(t);
            t.start();
        }
        for (Thread t : workers) {
            t.join();
        }
        System.out.println("   unsynchronized value (may be < " + (threads * increments) + "): " + unsafe.value());
        System.out.println("   synchronized   value (always " + (threads * increments) + "): " + safe.value());
        return new long[] { unsafe.value(), safe.value() };
    }

    /** A counter that can be switched between synchronized and unsafe mode. */
    public static final class Counter {

        private final boolean synchronizedMode;
        private int value;

        public Counter(boolean synchronizedMode) {
            this.synchronizedMode = synchronizedMode;
        }

        public void increment() {
            if (synchronizedMode) {
                synchronized (this) { // only one thread at a time
                    value++;
                }
            } else {
                value++; // read-modify-write is NOT atomic
            }
        }

        public int value() {
            synchronized (this) {
                return value;
            }
        }
    }

    /** Helper used by tests: creates a bazar record in a background thread. */
    public static Thread backgroundBazar(MessAccount account, Money amount, String market, LocalDate date) {
        Thread t = new Thread(() -> {
            BazarRecord bazar = account.addBazar(date, amount, market, "background purchase");
            System.out.println("   background thread added " + bazar.describe());
        });
        t.start();
        return t;
    }
}
