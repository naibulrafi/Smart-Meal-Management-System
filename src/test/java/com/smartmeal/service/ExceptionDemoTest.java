package com.smartmeal.service;

import com.smartmeal.exception.InvalidAmountException;
import com.smartmeal.model.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Exception handling demonstrations must actually behave as documented. */
class ExceptionDemoTest {

    @Test
    @DisplayName("try-catch-finally: finally always runs")
    void tryCatchFinally() throws Exception {
        UserService users = new UserService();
        MessAccount account = new MessAccount(users);
        var member = UserService.newMember("a", "p", "A", "1", "A-1");
        users.addUser(member);
        account.registerMember(member);

        List<String> log = ExceptionDemo.showTryCatchFinally(account, member.getId());
        assertEquals("start", log.get(0));
        assertTrue(log.get(1).startsWith("caught InvalidAmountException"));
        assertEquals("finally: transaction attempt finished", log.get(log.size() - 1));
    }

    @Test
    @DisplayName("throw + custom exception")
    void throwCustomException() {
        assertThrows(InvalidAmountException.class, () -> ExceptionDemo.requirePositiveAmount(Money.zero()));
        assertDoesNotThrow(() -> ExceptionDemo.requirePositiveAmount(Money.of(1)));
    }

    @Test
    @DisplayName("NumberFormatException is wrapped and keeps its cause")
    void parseAmountOrFail() {
        InvalidAmountException e = assertThrows(InvalidAmountException.class,
                () -> ExceptionDemo.parseAmountOrFail("abc"));
        assertTrue(e.getCause() instanceof NumberFormatException);
    }

    @Test
    @DisplayName("try-with-resources reads a real file and closes it")
    void tryWithResources() throws Exception {
        Path file = Files.createTempFile("meal", ".txt");
        Files.writeString(file, "first line\nsecond line");
        assertEquals("first line", ExceptionDemo.readFirstLine(file.toString()));
        Files.deleteIfExists(file);

        assertThrows(java.io.IOException.class,
                () -> ExceptionDemo.readFirstLine("no-such-file-xyz.txt"));
    }

    @Test
    @DisplayName("multi-catch catches null transactions")
    void multiCatch() {
        assertTrue(ExceptionDemo.safeDescribeTransaction(null).startsWith("Bad transaction data"));
    }

    @Test
    @DisplayName("one catch block handles the whole domain exception family")
    void handleAnyDomainError() {
        String result = ExceptionDemo.handleAnyDomainError(() -> ExceptionDemo.requirePositiveAmount(Money.of(-1)));
        assertTrue(result.startsWith("Domain error (InvalidAmountException)"));
    }
}
