package com.smartmeal.controller;

import com.smartmeal.dto.DashboardResponse;
import com.smartmeal.dto.ReportResponse;
import com.smartmeal.service.ReportService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

/**
 * Reports and dashboards.
 *
 * <pre>
 *   GET /api/reports/monthly?month=2026-11              JSON report
 *   GET /api/reports/monthly/text?month=2026-11         plain text report
 *   GET /api/reports/dashboard/{memberId}?month=...     member dashboard
 * </pre>
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/monthly")
    public ReportResponse monthly(@RequestParam(required = false) String month, HttpSession session) {
        return reportService.monthlyReport(month, SessionUser.requireMessOwnerId(session));
    }

    @GetMapping(value = "/monthly/text", produces = MediaType.TEXT_PLAIN_VALUE)
    public String monthlyText(@RequestParam(required = false) String month, HttpSession session) {
        return reportService.monthlyReportText(month, SessionUser.requireMessOwnerId(session));
    }

    @GetMapping("/dashboard/{memberId}")
    public DashboardResponse dashboard(@PathVariable Long memberId,
            @RequestParam(required = false) String month) {
        return reportService.dashboard(memberId, month);
    }
}
