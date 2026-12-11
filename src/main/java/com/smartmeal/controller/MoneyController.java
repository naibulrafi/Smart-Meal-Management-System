package com.smartmeal.controller;

import com.smartmeal.dto.ActionResult;
import com.smartmeal.dto.DepositRequest;
import com.smartmeal.dto.ExpenseRequest;
import com.smartmeal.dto.TransactionResponse;
import com.smartmeal.entity.TransactionEntity;
import com.smartmeal.service.MealAccountService;
import com.smartmeal.service.ReportService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Money endpoints: deposits, bazar, other expenses and transaction history.
 *
 * <pre>
 *   GET    /api/money/deposits?month=2026-11
 *   POST   /api/money/deposits
 *   GET    /api/money/expenses?month=2026-11
 *   POST   /api/money/expenses           kind = BAZAR | OTHER
 *   GET    /api/money/transactions?month=2026-11[&amp;memberId=3]
 *   DELETE /api/money/transactions/{id}
 * </pre>
 */
@RestController
@RequestMapping("/api/money")
public class MoneyController {

    private final MealAccountService accountService;
    private final ReportService reportService;

    public MoneyController(MealAccountService accountService, ReportService reportService) {
        this.accountService = accountService;
        this.reportService = reportService;
    }

    @PostMapping("/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse addDeposit(@Valid @RequestBody DepositRequest request, HttpSession session) {
        TransactionEntity saved = accountService.addDeposit(request.memberId(), request.date(),
                request.amount(), request.paymentMethod(), request.note(),
                SessionUser.requireMessOwnerId(session));
        return reportService.toTransactionResponse(saved, null);
    }

    @PostMapping("/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse addExpense(@Valid @RequestBody ExpenseRequest request, HttpSession session) {
        return reportService.toTransactionResponse(
                accountService.addExpense(request, SessionUser.requireMessOwnerId(session)), null);
    }

    @GetMapping("/transactions")
    public List<TransactionResponse> transactions(@RequestParam(required = false) String month,
            @RequestParam(required = false) Long memberId, HttpSession session) {
        return reportService.transactions(month, memberId, SessionUser.requireMessOwnerId(session));
    }

    @DeleteMapping("/transactions/{id}")
    public ActionResult delete(@PathVariable Long id, HttpSession session) {
        accountService.deleteTransaction(id, SessionUser.requireMessOwnerId(session));
        return ActionResult.done("Transaction deleted", 1);
    }
}
