package com.smartmeal.controller;

import com.smartmeal.dto.DashboardResponse;
import com.smartmeal.dto.ExpenseRequest;
import com.smartmeal.dto.MealRequest;
import com.smartmeal.dto.MemberRequest;
import com.smartmeal.dto.ReportResponse;
import com.smartmeal.service.AuthService;
import com.smartmeal.service.MealAccountService;
import com.smartmeal.service.PdfReportService;
import com.smartmeal.service.MonthSupport;
import com.smartmeal.service.RegistrationService;
import com.smartmeal.service.SuperAdminService;
import com.smartmeal.service.ReportService;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Server-rendered Thymeleaf interface (MVC controller).
 *
 * <p>
 * This class is deliberately thin: it reads the session, validates the role,
 * calls the <b>existing</b> services ({@link AuthService},
 * {@link MealAccountService}, {@link ReportService}) and chooses a template.
 * Every calculation, validation and exception stays in the service layer, so
 * the web pages and the REST API under {@code /api} share one source of truth.
 * </p>
 *
 * <p>
 * Roles:
 * </p>
 * <ul>
 * <li><b>ADMIN / MANAGER</b> - admin dashboard, members, meals, deposits,
 * expenses, reports, any member's balance.</li>
 * <li><b>MEMBER / STAFF</b> - member dashboard, own balance, read-only
 * meals/deposits/expense summaries.</li>
 * </ul>
 */
@Controller
public class WebController {

    private final AuthService auth;
    private final MealAccountService meals;
    private final ReportService reports;
    private final PdfReportService pdfReports;
    private final RegistrationService registrations;
    private final SuperAdminService superAdmin;

    public WebController(AuthService auth, MealAccountService meals, ReportService reports,
            PdfReportService pdfReports, RegistrationService registrations,
            SuperAdminService superAdmin) {
        this.auth = auth;
        this.meals = meals;
        this.reports = reports;
        this.pdfReports = pdfReports;
        this.registrations = registrations;
        this.superAdmin = superAdmin;
    }

    // ==================================================================
    // Authentication
    // ==================================================================

    @GetMapping("/")
    public String root(HttpSession session) {
        return SessionUser.isLoggedIn(session) ? "redirect:/dashboard" : "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage(HttpSession session) {
        return SessionUser.isLoggedIn(session) ? "redirect:/dashboard" : "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username, @RequestParam String password,
            HttpSession session, HttpServletRequest request, RedirectAttributes flash) {
        try {
            var user = auth.login(username, password);
            request.changeSessionId();
            session.setAttribute(SessionUser.USER_ID, user.userId());
            session.setAttribute(SessionUser.USERNAME, user.username());
            session.setAttribute(SessionUser.FULL_NAME, user.fullName());
            session.setAttribute(SessionUser.ROLE, user.role());
            session.setAttribute(SessionUser.ROLE_TAG, user.roleTag());
            session.setAttribute(SessionUser.ADMIN_LEVEL, user.adminLevel());
            session.setAttribute(SessionUser.DASHBOARD_TITLE, user.dashboardTitle());
            session.setAttribute(SessionUser.MESS_OWNER_ID, user.messOwnerId());
            session.setAttribute(SessionUser.SUPER_ADMIN, user.superAdmin());
            session.setAttribute(SessionUser.MESS_NAME, user.messName());
            return "redirect:/dashboard";
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/login";
        }
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login?logout";
    }

    // ==================================================================
    // Register as Meal Manager (public) + super-admin approval
    // ==================================================================

    @GetMapping("/register")
    public String registerPage(HttpSession session) {
        return SessionUser.isLoggedIn(session) ? "redirect:/dashboard" : "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String fullName, @RequestParam String username,
            @RequestParam String password, @RequestParam String confirmPassword,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String messName,
            RedirectAttributes flash) {
        try {
            if (!password.equals(confirmPassword)) {
                throw new IllegalArgumentException("Password and confirmation do not match");
            }
            registrations.register(fullName, username, password, phone, messName);
            return "redirect:/register/done";
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/register";
        }
    }

    /** Confirmation page shown after a registration request is submitted. */
    @GetMapping("/register/done")
    public String registrationDone() {
        return "registration-done";
    }

    /** Super admin only: pending meal-manager applications. */
    @GetMapping("/admin/registrations")
    public String registrationRequests(HttpSession session, Model model) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        model.addAttribute("activePage", "registrations");
        model.addAttribute("requests", registrations.pendingRequests());
        return "admin/registrations";
    }

    @PostMapping("/admin/registrations/{id}/approve")
    public String approveRegistration(@PathVariable Long id,
            @RequestParam(required = false) java.math.BigDecimal amount,
            HttpSession session, RedirectAttributes flash) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            var manager = registrations.approve(id, amount);
            flash.addFlashAttribute("success", "Approved. " + manager.getFullName()
                    + " can now sign in as a meal manager with their own empty mess.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/registrations";
    }

    @PostMapping("/admin/registrations/{id}/reject")
    public String rejectRegistration(@PathVariable Long id, HttpSession session,
            RedirectAttributes flash) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            registrations.reject(id);
            flash.addFlashAttribute("success", "Registration request rejected and removed.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/registrations";
    }

    // ==================================================================
    // Super admin: managers and subscriptions
    // ==================================================================

    @GetMapping("/admin/managers")
    public String managers(@RequestParam(required = false) String q,
            HttpSession session, Model model) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        var managers = superAdmin.managers(q);
        model.addAttribute("activePage", "managers");
        model.addAttribute("managers", managers);
        model.addAttribute("totalManagers", superAdmin.managers().size());
        model.addAttribute("q", q == null ? "" : q);
        return "admin/managers";
    }

    /** Super admin only: subscription payment history with search. */
    @GetMapping("/admin/payments")
    public String payments(@RequestParam(required = false) String q,
            HttpSession session, Model model) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        var history = superAdmin.paymentHistory(q);
        model.addAttribute("activePage", "payments");
        model.addAttribute("payments", history);
        model.addAttribute("totalCollected", history.stream()
                .map(p -> p.getAmount() == null ? java.math.BigDecimal.ZERO : p.getAmount())
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        model.addAttribute("q", q == null ? "" : q);
        return "admin/payments";
    }

    @PostMapping("/admin/managers/{id}/extend")
    public String extendManager(@PathVariable Long id,
            @RequestParam(required = false) java.math.BigDecimal amount,
            HttpSession session, RedirectAttributes flash) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            superAdmin.extendSubscription(id, amount);
            flash.addFlashAttribute("success", "Subscription extended by 1 month.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/managers";
    }

    @PostMapping("/admin/managers/{id}/deactivate")
    public String deactivateManager(@PathVariable Long id, HttpSession session,
            RedirectAttributes flash) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            superAdmin.deactivateManager(id);
            flash.addFlashAttribute("success", "Manager deactivated. Their data is preserved.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/managers";
    }

    @PostMapping("/admin/managers/{id}/reactivate")
    public String reactivateManager(@PathVariable Long id, HttpSession session,
            RedirectAttributes flash) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            superAdmin.reactivateManager(id);
            flash.addFlashAttribute("success", "Manager reactivated.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/managers";
    }

    @PostMapping("/admin/managers/reset-password")
    public String resetManagerPassword(@RequestParam Long managerId, @RequestParam String newPassword,
            HttpSession session, RedirectAttributes flash) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            superAdmin.resetManagerPassword(managerId, newPassword);
            flash.addFlashAttribute("success",
                    "Manager password reset. Share the new password with the manager securely.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/managers";
    }

    @PostMapping("/admin/managers/{id}/remove")
    public String removeManager(@PathVariable Long id, HttpSession session, RedirectAttributes flash) {
        if (!SessionUser.isSuperAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            superAdmin.removeManager(id);
            flash.addFlashAttribute("success", "Manager and their mess data removed permanently.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/managers";
    }

    // ==================================================================
    // Password change (own account) + admin reset
    // ==================================================================

    @GetMapping("/change-password")
    public String changePasswordPage(HttpSession session, Model model) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        model.addAttribute("activePage", "password");
        return "change-password";
    }

    @PostMapping("/change-password")
    public String changePassword(@RequestParam String currentPassword,
            @RequestParam String newPassword, @RequestParam String confirmPassword,
            HttpSession session, RedirectAttributes flash) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        try {
            if (!newPassword.equals(confirmPassword)) {
                throw new IllegalArgumentException("New password and confirmation do not match");
            }
            auth.changePassword(SessionUser.id(session), currentPassword, newPassword);
            flash.addFlashAttribute("success",
                    "Password changed successfully. Use the new password next time you sign in.");
            return "redirect:/dashboard";
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/change-password";
        }
    }

    /** Admin-only: reset a member's password (e.g. they forgot it). */
    @PostMapping("/members/reset-password")
    public String resetMemberPassword(@RequestParam Long memberId, @RequestParam String newPassword,
            HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            auth.resetPassword(memberId, newPassword, SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success",
                    "Password reset. Share the new password with the member securely.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/members";
    }

    // ==================================================================
    // Dashboard - role dispatch
    // ==================================================================

    /**
     * Sends the user to the dashboard that belongs to their role. The REST
     * API calls these same services ({@code /api/reports/*}).
     */
    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false) String month, HttpSession session, Model model) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        if (SessionUser.isSuperAdmin(session)) {
            loadPlatformDashboard(session, model);
            return "admin/platform-dashboard";
        }
        if (SessionUser.isAdmin(session)) {
            loadAdminDashboard(month, session, model);
            return "admin/dashboard";
        }
        loadMemberDashboard(month, session, model);
        return "member/dashboard";
    }

    // ==================================================================
    // Admin dashboard
    // ==================================================================

    @GetMapping("/admin/dashboard")
    public String adminDashboard(@RequestParam(required = false) String month, HttpSession session, Model model) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        if (SessionUser.isSuperAdmin(session)) {
            loadPlatformDashboard(session, model);
            return "admin/platform-dashboard";
        }
        loadAdminDashboard(month, session, model);
        return "admin/dashboard";
    }

    /** Super admin home: platform overview, no mess accounts. */
    private void loadPlatformDashboard(HttpSession session, Model model) {
        model.addAttribute("activePage", "dashboard");
        model.addAttribute("stats", superAdmin.platformStats());
        model.addAttribute("pendingRequests", registrations.pendingCount());
        model.addAttribute("expiringSoon", superAdmin.expiringSoon());
        model.addAttribute("recentManagers", superAdmin.managers().stream()
                .sorted((a, b) -> b.approvedAt().compareTo(a.approvedAt()))
                .limit(5).toList());
    }

    private void loadAdminDashboard(String month, HttpSession session, Model model) {
        String selectedMonth = normalizeMonth(month);
        Long messId = SessionUser.messOwnerId(session);
        String messName = SessionUser.messName(session);
        if (SessionUser.isSuperAdmin(session)) {
            model.addAttribute("dashboardHeading", "Super Admin Dashboard");
            model.addAttribute("dashboardSubtitle",
                    "Meal Manager BD platform and your mess at a glance.");
        } else {
            model.addAttribute("dashboardHeading",
                    messName != null && !messName.isBlank() ? messName : "Manager Dashboard");
            model.addAttribute("dashboardSubtitle", "Manager dashboard - mess accounts at a glance.");
        }
        model.addAttribute("activePage", "dashboard");
        model.addAttribute("month", selectedMonth);
        model.addAttribute("report", reports.monthlyReport(selectedMonth, messId));
        var dashboardMembers = auth.listMembers(selectedMonth, messId).stream()
                .sorted((a, b) -> b.due().compareTo(a.due()))
                .toList();
        model.addAttribute("members", dashboardMembers);
        model.addAttribute("totalDue", dashboardMembers.stream()
                .map(m -> m.due().signum() > 0 ? m.due() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("todayMeals", meals.todayMeals(messId));
        var latest = reports.transactions(selectedMonth, null, messId);
        model.addAttribute("transactions", latest);
        model.addAttribute("recentTransactions", latest.stream().limit(8).toList());
    }

    // ==================================================================
    // Member dashboard
    // ==================================================================

    @GetMapping("/member/dashboard")
    public String memberDashboard(@RequestParam(required = false) String month, HttpSession session, Model model) {
        if (!SessionUser.isMember(session)) {
            return "redirect:/dashboard";
        }
        loadMemberDashboard(month, session, model);
        return "member/dashboard";
    }

    private void loadMemberDashboard(String month, HttpSession session, Model model) {
        String selectedMonth = normalizeMonth(month);
        DashboardResponse data = reports.dashboard(SessionUser.id(session), selectedMonth);
        model.addAttribute("activePage", "dashboard");
        model.addAttribute("month", selectedMonth);
        model.addAttribute("dash", data);
        model.addAttribute("report", reports.monthlyReport(selectedMonth, SessionUser.messOwnerId(session)));
    }

    // ==================================================================
    // Individual balance
    // ==================================================================

    /** Admin: balances of every member for the selected month. */
    @GetMapping("/balances")
    public String balances(@RequestParam(required = false) String month, HttpSession session, Model model) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        String selectedMonth = normalizeMonth(month);
        model.addAttribute("activePage", "balances");
        model.addAttribute("month", selectedMonth);
        Long messId = SessionUser.messOwnerId(session);
        model.addAttribute("report", reports.monthlyReport(selectedMonth, messId));
        model.addAttribute("members", auth.listMembers(selectedMonth, messId));
        return "balances";
    }

    /**
     * One member's individual balance page. A member may only open their own
     * page; admins may open anyone's.
     */
    @GetMapping("/balance/{memberId}")
    public String balanceOf(@PathVariable Long memberId, @RequestParam(required = false) String month,
            HttpSession session, Model model) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        if (!SessionUser.isAdmin(session) && !memberId.equals(SessionUser.id(session))) {
            model.addAttribute("message", "You can only view your own balance.");
            return "error/403";
        }
        if (SessionUser.isAdmin(session) && !memberId.equals(SessionUser.id(session))) {
            try {
                var target = auth.requireEntity(memberId);
                if (!SessionUser.messOwnerId(session).equals(target.getMessOwnerId())) {
                    model.addAttribute("message", "That member belongs to another mess.");
                    return "error/403";
                }
            } catch (RuntimeException ex) {
                model.addAttribute("message", ex.getMessage());
                return "error/404";
            }
        }
        String selectedMonth = normalizeMonth(month);
        DashboardResponse data;
        try {
            data = reports.dashboard(memberId, selectedMonth);
        } catch (RuntimeException ex) {
            model.addAttribute("message", ex.getMessage());
            return "error/404";
        }
        model.addAttribute("activePage", "balance");
        model.addAttribute("month", selectedMonth);
        model.addAttribute("dash", data);
        model.addAttribute("isAdminView", SessionUser.isAdmin(session) && !memberId.equals(SessionUser.id(session)));
        return "balance-detail";
    }

    /** Convenience route: a signed-in user opens their own balance. */
    @GetMapping("/my-balance")
    public String myBalance(@RequestParam(required = false) String month, HttpSession session) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        Long id = SessionUser.id(session);
        String query = month == null || month.isBlank() ? "" : "?month=" + month;
        return "redirect:/balance/" + id + query;
    }

    // ==================================================================
    // Members (admin only)
    // ==================================================================

    @GetMapping("/members")
    public String members(@RequestParam(required = false) String month, HttpSession session, Model model) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        if (!SessionUser.isAdmin(session)) {
            return "redirect:/dashboard";
        }
        String selectedMonth = normalizeMonth(month);
        model.addAttribute("activePage", "members");
        model.addAttribute("month", selectedMonth);
        model.addAttribute("members", auth.listMembers(selectedMonth, SessionUser.messOwnerId(session)));
        return "members";
    }

    @PostMapping("/members")
    public String addMember(@RequestParam String username, @RequestParam String password,
            @RequestParam String fullName, @RequestParam(required = false) String phone,
            @RequestParam(required = false) String roomNo,
            @RequestParam(defaultValue = "MEMBER") String role,
            HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            auth.createMember(new MemberRequest(username, password, fullName, phone, roomNo, role),
                    SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Member '" + fullName + "' added successfully.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/members";
    }

    @PostMapping("/deactivate/{id}")
    public String deactivate(@PathVariable Long id, HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            // the target's own role (not the session's) decides the redirect:
            // after deactivation the old session must not be trusted
            boolean self = id.equals(SessionUser.id(session));
            auth.deactivateMember(id, SessionUser.messOwnerId(session));
            if (self) {
                session.invalidate();
                return "redirect:/login?deactivated";
            }
            flash.addFlashAttribute("success", "Member deactivated. Their history is preserved.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/members";
    }

    /** Undo a soft delete (no session to end: the account was signed out already). */
    @PostMapping("/reactivate/{id}")
    public String reactivate(@PathVariable Long id, HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            auth.activateMember(id, SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Member reactivated. They can sign in again.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/members";
    }

    // ==================================================================
    // Meals
    // ==================================================================

    @GetMapping("/meals")
    public String mealPage(@RequestParam(required = false) String month,
            @RequestParam(required = false) Long edit, HttpSession session, Model model) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        String selectedMonth = normalizeMonth(month);
        boolean admin = SessionUser.isAdmin(session);
        model.addAttribute("activePage", "meals");
        model.addAttribute("month", selectedMonth);
        model.addAttribute("admin", admin);
        if (admin) {
            model.addAttribute("members", auth.listMembers(selectedMonth, SessionUser.messOwnerId(session)));
            model.addAttribute("mealRows", meals.listMeals(selectedMonth, null, SessionUser.messOwnerId(session)));
        } else {
            model.addAttribute("mealRows",
                    meals.listMeals(selectedMonth, SessionUser.id(session), SessionUser.messOwnerId(session)));
        }
        model.addAttribute("today", LocalDate.now());
        if (edit != null) {
            try {
                var editingMeal = meals.getMeal(edit, SessionUser.messOwnerId(session));
                if (admin || editingMeal.getMemberId().equals(SessionUser.id(session))) {
                    model.addAttribute("editing", editingMeal);
                }
            } catch (RuntimeException ignored) {
                // unknown/other-mess id: just show the normal page
            }
        }
        return "meals";
    }

    @PostMapping("/meals")
    public String saveMeal(@RequestParam Long memberId, @RequestParam LocalDate date,
            @RequestParam(defaultValue = "0") int breakfast, @RequestParam(defaultValue = "0") int lunch,
            @RequestParam(defaultValue = "0") int dinner, @RequestParam(required = false) String note,
            HttpSession session, RedirectAttributes flash) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        boolean admin = SessionUser.isAdmin(session);
        if (!admin && !memberId.equals(SessionUser.id(session))) {
            flash.addFlashAttribute("error", "You can only record your own meals.");
            return "redirect:/meals";
        }
        try {
            meals.saveMeal(new MealRequest(memberId, date, breakfast, lunch, dinner, note),
                    SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Meal record saved.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/meals";
    }

    /** Manager: set the same meal counts for every active member on one day. */
    @PostMapping("/meals/all")
    public String saveMealForAll(@RequestParam LocalDate date,
            @RequestParam(defaultValue = "0") int breakfast,
            @RequestParam(defaultValue = "0") int lunch,
            @RequestParam(defaultValue = "0") int dinner,
            HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            int updated = meals.saveMealForAll(date, breakfast, lunch, dinner,
                    SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success",
                    "Meal set for " + updated + " member(s) on " + date + ".");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/meals";
    }

    @PostMapping("/meals/{id}/delete")
    public String deleteMeal(@PathVariable Long id, @RequestParam(required = false) String month,
            HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            meals.deleteMeal(id, SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Meal record deleted.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/meals?month=" + normalizeMonth(month);
    }

    // ==================================================================
    // Deposits
    // ==================================================================

    @GetMapping("/deposits")
    public String depositPage(@RequestParam(required = false) String month,
            @RequestParam(required = false) Long edit, HttpSession session, Model model) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        String selectedMonth = normalizeMonth(month);
        boolean admin = SessionUser.isAdmin(session);
        model.addAttribute("activePage", "deposits");
        model.addAttribute("month", selectedMonth);
        model.addAttribute("admin", admin);
        model.addAttribute("report", reports.monthlyReport(selectedMonth, SessionUser.messOwnerId(session)));
        if (admin) {
            model.addAttribute("members", auth.listMembers(selectedMonth, SessionUser.messOwnerId(session)));
            model.addAttribute("deposits",
                    reports.transactions(selectedMonth, null, SessionUser.messOwnerId(session)).stream()
                    .filter(t -> "DEPOSIT".equals(t.type())).toList());
            if (edit != null) {
                try {
                    model.addAttribute("editing", meals.getTransaction(edit,
                            SessionUser.messOwnerId(session)));
                } catch (RuntimeException ignored) {
                    // unknown/other-mess id: just show the normal page
                }
            }
        }
        return "deposits";
    }

    @PostMapping("/deposits")
    public String addDeposit(@RequestParam Long memberId, @RequestParam LocalDate date,
            @RequestParam BigDecimal amount, @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) String note, HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            meals.addDeposit(memberId, date, amount, paymentMethod, note, SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Deposit recorded.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/deposits";
    }

    /** Admin-only: edit a deposit (delete stays for wrong entries). */
    @PostMapping("/deposits/{id}/edit")
    public String editDeposit(@PathVariable Long id, @RequestParam Long memberId,
            @RequestParam LocalDate date, @RequestParam BigDecimal amount,
            @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) String note,
            @RequestParam(required = false) String month,
            HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            meals.updateDeposit(id, memberId, date, amount, paymentMethod, note,
                    SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Deposit updated.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/deposits?month=" + normalizeMonth(month);
    }

    /** Admin-only: remove a wrongly entered deposit. */
    @PostMapping("/deposits/{id}/delete")
    public String deleteDeposit(@PathVariable Long id, @RequestParam(required = false) String month,
            HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            meals.deleteTransaction(id, SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Deposit entry deleted.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/deposits?month=" + normalizeMonth(month);
    }

    // ==================================================================
    // Expenses
    // ==================================================================

    @GetMapping("/expenses")
    public String expensePage(@RequestParam(required = false) String month,
            @RequestParam(required = false) Long edit, HttpSession session, Model model) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        String selectedMonth = normalizeMonth(month);
        boolean admin = SessionUser.isAdmin(session);
        model.addAttribute("activePage", "expenses");
        model.addAttribute("month", selectedMonth);
        model.addAttribute("admin", admin);
        model.addAttribute("report", reports.monthlyReport(selectedMonth, SessionUser.messOwnerId(session)));
        model.addAttribute("expenses",
                reports.transactions(selectedMonth, null, SessionUser.messOwnerId(session)).stream()
                .filter(t -> !"DEPOSIT".equals(t.type())).toList());
        if (admin && edit != null) {
            try {
                model.addAttribute("editing", meals.getTransaction(edit,
                        SessionUser.messOwnerId(session)));
            } catch (RuntimeException ignored) {
                // unknown/other-mess id: just show the normal page
            }
        }
        return "expenses";
    }

    @PostMapping("/expenses")
    public String addExpense(@RequestParam String kind, @RequestParam LocalDate date, @RequestParam BigDecimal amount,
            @RequestParam(required = false) String category, @RequestParam(required = false) String vendor,
            @RequestParam(required = false) String note, HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            meals.addExpense(new ExpenseRequest(kind, date, amount, category, vendor, note),
                    SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Expense recorded.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/expenses";
    }

    /** Admin-only: edit an expense (delete stays for wrong entries). */
    @PostMapping("/expenses/{id}/edit")
    public String editExpense(@PathVariable Long id, @RequestParam String kind,
            @RequestParam LocalDate date, @RequestParam BigDecimal amount,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String vendor,
            @RequestParam(required = false) String note,
            @RequestParam(required = false) String month,
            HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            meals.updateExpense(id, new ExpenseRequest(kind, date, amount, category, vendor, note),
                    SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Expense updated.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/expenses?month=" + normalizeMonth(month);
    }

    /** Admin-only: remove a wrongly entered bazar/other expense. */
    @PostMapping("/expenses/{id}/delete")
    public String deleteExpense(@PathVariable Long id, @RequestParam(required = false) String month,
            HttpSession session, RedirectAttributes flash) {
        if (!adminOnly(session)) {
            return "redirect:/dashboard";
        }
        try {
            meals.deleteTransaction(id, SessionUser.messOwnerId(session));
            flash.addFlashAttribute("success", "Expense entry deleted.");
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/expenses?month=" + normalizeMonth(month);
    }

    // ==================================================================
    // Monthly reports
    // ==================================================================

    @GetMapping("/reports")
    public String report(@RequestParam(required = false) String month, HttpSession session, Model model) {
        if (!SessionUser.isLoggedIn(session)) {
            return "redirect:/login";
        }
        String selectedMonth = normalizeMonth(month);
        ReportResponse report = reports.monthlyReport(selectedMonth, SessionUser.messOwnerId(session));
        model.addAttribute("activePage", "reports");
        model.addAttribute("month", selectedMonth);
        model.addAttribute("report", report);
        model.addAttribute("admin", SessionUser.isAdmin(session));
        model.addAttribute("myRow", report.members().stream()
                .filter(row -> row.memberId().equals(SessionUser.id(session)))
                .findFirst().orElse(null));
        return "reports";
    }

    /**
     * Downloads the monthly report as a .txt file. This lives in the web
     * layer (not /api) because the legacy REST API is blocked in production.
     */
    @GetMapping("/reports/text")
    public ResponseEntity<String> downloadTextReport(@RequestParam(required = false) String month,
            HttpSession session) {
        if (!SessionUser.isLoggedIn(session)) {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header(HttpHeaders.LOCATION, "/login").build();
        }
        String selectedMonth = normalizeMonth(month);
        String body = reports.monthlyReportText(selectedMonth, SessionUser.messOwnerId(session));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"meal-manager-report-" + selectedMonth + ".txt\"")
                .body(body);
    }

    /** Downloads the monthly report as a PDF file. */
    @GetMapping("/reports/pdf")
    public ResponseEntity<byte[]> downloadPdfReport(@RequestParam(required = false) String month,
            HttpSession session) {
        if (!SessionUser.isLoggedIn(session)) {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header(HttpHeaders.LOCATION, "/login").build();
        }
        String selectedMonth = normalizeMonth(month);
        byte[] pdf = pdfReports.monthlyReportPdf(selectedMonth, SessionUser.messOwnerId(session));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"meal-manager-report-" + selectedMonth + ".pdf\"")
                .body(pdf);
    }

    // ==================================================================
    // Helpers
    // ==================================================================

    /**
     * Admin-only guard that also gives a friendly redirect instead of a blank 403.
     */
    private boolean adminOnly(HttpSession session) {
        return SessionUser.isAdmin(session);
    }

    /** Missing/invalid month -> current month (never throws for a normal user). */
    private String normalizeMonth(String month) {
        try {
            return MonthSupport.parse(month).toString();
        } catch (IllegalArgumentException ex) {
            return YearMonth.now().toString();
        }
    }
}
