package com.smartmeal.service;

import com.smartmeal.exception.InvalidAmountException;
import com.smartmeal.exception.MealManagerException;
import com.smartmeal.exception.UserNotFoundException;
import com.smartmeal.model.Money;
import com.smartmeal.model.Transaction;
import com.smartmeal.util.MoneyUtils;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * Runnable demonstrations of Java exception handling, used in class and in the
 * viva.
 *
 * <p>
 * SYLLABUS ----- Exception Handling (Final): every part of the syllabus is
 * shown here - {@code try-catch-finally}, multi-catch, {@code throw},
 * {@code throws}, custom exceptions and {@code try-with-resources}.
 * </p>
 */
public final class ExceptionDemo {

    private ExceptionDemo() {
    }

    // ---------------------------------------------------------------
    // 1. try-catch-finally
    // ---------------------------------------------------------------
    /**
     * Demonstrates {@code try-catch-finally}: <em>finally</em> always runs,
     * whether or not an exception was thrown.
     *
     * @return the text lines printed, so a test can assert them
     */
    public static List<String> showTryCatchFinally(MessAccount account, Long memberId) {
        List<String> log = new java.util.ArrayList<>();
        log.add("start");
        try {
            account.addDeposit(memberId, LocalDate.now(), Money.of("-100"), "CASH", "bad input");
            log.add("deposit accepted (should not happen)");
        } catch (InvalidAmountException e) {
            // recoverable business error: tell the user, keep the app running
            log.add("caught InvalidAmountException: " + e.getMessage());
        } catch (UserNotFoundException e) {
            log.add("caught UserNotFoundException: " + e.getMessage());
        } finally {
            // cleanup code that MUST run
            log.add("finally: transaction attempt finished");
        }
        return log;
    }

    // ---------------------------------------------------------------
    // 2. throw / throws with a custom exception
    // ---------------------------------------------------------------
    /**
     * Throws a custom exception with {@code throw}; the {@code throws} clause
     * tells every caller what can go wrong.
     *
     * @throws InvalidAmountException when the amount is not positive
     */
    public static void requirePositiveAmount(Money amount) throws InvalidAmountException {
        if (amount == null || !amount.isPositive()) {
            throw new InvalidAmountException("Amount must be greater than zero"); // throw
        }
    }

    // ---------------------------------------------------------------
    // 3. Multi-catch and the exception hierarchy
    // ---------------------------------------------------------------
    /**
     * Multi-catch: one {@code catch} block handles two <em>unrelated</em>
     * exception types with the syntax {@code (A | B e)}.
     *
     * @return a message describing what happened
     */
    public static String safeDescribeTransaction(Transaction transaction) {
        try {
            return transaction.describe();
        } catch (IllegalArgumentException | NullPointerException e) {
            // a null transaction makes transaction.describe() throw NullPointerException
            return "Bad transaction data: " + e.getMessage();
        } finally {
            // nothing to clean here, but shows the guarantee of finally
            System.out.println("[audit] describe called for " + transaction);
        }
    }

    /**
     * A functional interface for actions that may throw a domain exception,
     * so we can wrap the checked exception inside a lambda.
     */
    @FunctionalInterface
    public interface DomainAction {
        void run() throws MealManagerException;
    }

    /** One catch block for the whole <em>family</em> of app exceptions. */
    public static String handleAnyDomainError(DomainAction action) {
        try {
            action.run();
            return "OK";
        } catch (MealManagerException e) {
            // MealManagerException is our root; every subclass is caught here too
            return "Domain error (" + e.getClass().getSimpleName() + "): " + e.getMessage();
        } catch (RuntimeException e) {
            return "Programming error (" + e.getClass().getSimpleName() + "): " + e.getMessage();
        }
    }

    /** True when the catch for the checked exception above actually triggers. */
    public static String requireTransaction(Transaction transaction) throws IllegalArgumentException {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaction was not found");
        }
        return transaction.describe();
    }

    // ---------------------------------------------------------------
    // 4. Checked IOException + try-with-resources
    // ---------------------------------------------------------------
    /**
     * Reads the first line of a file. {@code BufferedReader} is closed
     * automatically because it is declared inside the parentheses
     * (try-with-resources) - no {@code finally} needed.
     *
     * @throws IOException when the file cannot be read (checked exception)
     */
    public static String readFirstLine(String path) throws IOException {
        try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
            String line = reader.readLine();
            return line == null ? "" : line;
        }
    }

    /**
     * Converts user text to money, turning NumberFormatException into our
     * exception.
     */
    public static Money parseAmountOrFail(String text) throws InvalidAmountException {
        try {
            return MoneyUtils.toMoney(text);
        } catch (NumberFormatException e) {
            // re-throw as a domain exception, keeping the original cause
            throw new InvalidAmountException("'" + text + "' is not a valid amount", e);
        }
    }

    // ---------------------------------------------------------------
    // 5. The complete demo printed to the console
    // ---------------------------------------------------------------
    public static void run(MessAccount account, Long memberId) {
        System.out.println("=== EXCEPTION HANDLING DEMO ===");
        showTryCatchFinally(account, memberId).forEach(line -> System.out.println("  " + line));

        try {
            requirePositiveAmount(Money.of("-5"));
        } catch (InvalidAmountException e) {
            System.out.println("  throw -> " + e.getMessage());
        }

        try {
            parseAmountOrFail("abc");
        } catch (InvalidAmountException e) {
            System.out.println("  cause chain -> " + e.getMessage()
                    + " <- " + e.getCause().getClass().getSimpleName());
        }

        System.out.println("  handleAnyDomainError -> "
                + handleAnyDomainError(() -> requirePositiveAmount(Money.zero())));

        System.out.println("  multi-catch        -> " + safeDescribeTransaction(null));
        try {
            requireTransaction(null);
        } catch (IllegalArgumentException e) {
            // the declared (unchecked) exception, caught here on purpose
            System.out.println("  requireTransaction -> caught " + e.getClass().getSimpleName()
                    + ": " + e.getMessage());
        }
    }
}
