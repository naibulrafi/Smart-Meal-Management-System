package com.smartmeal.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import jakarta.servlet.http.Cookie;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Web-layer (Thymeleaf MVC) tests.
 *
 * <p>
 * Every request runs the real Spring context with the seeded H2 database, so
 * a template error, a missing model attribute or a broken role check makes
 * these tests fail. The REST API is covered by the API smoke script; here we
 * only verify that the server-rendered pages work and respect roles.
 * </p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class WebControllerTest {

        @Autowired
        private MockMvc mvc;

        @Autowired
        private com.smartmeal.repository.UserRepository userRepository;

        // ------------------------------------------------------------------
        // helpers
        // ------------------------------------------------------------------

        /** Signs in through the real login form and returns the session cookies. */
        private Cookie[] loginAs(String username, String password) throws Exception {
                MvcResult result = mvc.perform(post("/login")
                                .param("username", username)
                                .param("password", password))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"))
                                .andReturn();
                return result.getResponse().getCookies();
        }

        /** Looks the seeded user id up through the REST API (no hard-coded ids). */
        private long userIdOf(Cookie[] adminSession, String username) throws Exception {
                String json = mvc.perform(get("/api/members").cookie(adminSession))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();
                for (String chunk : json.split("\\{")) {
                if (chunk.contains("\"username\":\"" + username + "\",")) {
                                int key = chunk.indexOf("\"id\":");
                                int end = key + 5;
                                while (end < chunk.length() && Character.isDigit(chunk.charAt(end))) {
                        end++;
                                }
                                return Long.parseLong(chunk.substring(key + 5, end));
                }
                }
                throw new IllegalStateException("Seeded user not found: " + username);
        }

        // ------------------------------------------------------------------
        // authentication
        // ------------------------------------------------------------------

        @Test
        void rootRedirectsToLoginWhenAnonymous() throws Exception {
                mvc.perform(get("/"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login"));
        }

        @Test
        void loginPageRenders() throws Exception {
                mvc.perform(get("/login"))
                                .andExpect(status().isOk())
                                .andExpect(view().name("login"))
                                .andExpect(content().string(containsString("Sign in to your account")));
        }

        @Test
        void badLoginRedirectsBackWithError() throws Exception {
                mvc.perform(post("/login")
                                .param("username", "admin")
                                .param("password", "wrong-password"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));
        }

        @Test
        void dashboardRequiresLogin() throws Exception {
                mvc.perform(get("/dashboard"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login"));
                mvc.perform(get("/meals"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login"));
        }

        @Test
        void logoutInvalidatesSession() throws Exception {
                Cookie[] session = loginAs("admin", "admin123");
                mvc.perform(post("/logout").cookie(session))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login?logout"));

                // the browser session is now gone: any protected page bounces to /login
                mvc.perform(get("/members"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login"));
        }

        // ------------------------------------------------------------------
        // admin pages
        // ------------------------------------------------------------------

        @Test
        void adminSeesAdminDashboard() throws Exception {
                Cookie[] session = loginAs("admin", "admin123");

                // super admin lands on the platform overview, not a mess dashboard
                String page = mvc.perform(get("/dashboard").cookie(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("admin/platform-dashboard"))
                                .andExpect(model().attributeExists("stats", "pendingRequests"))
                                .andExpect(content().string(containsString("Super Admin Dashboard")))
                                .andExpect(content().string(containsString("Total managers")))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(page.contains(">Members<"),
                        "super admin menu must not contain mess pages");
                org.junit.jupiter.api.Assertions.assertTrue(page.contains("Manager Requests"));
        }

        @Test
        void adminCanOpenEveryManagementPage() throws Exception {
                Cookie[] session = loginAs("admin", "admin123");

                mvc.perform(get("/members").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("members"));
                mvc.perform(get("/meals").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("meals"));
                mvc.perform(get("/deposits").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("deposits"));
                mvc.perform(get("/expenses").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("expenses"));
                mvc.perform(get("/balances").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("balances"));
                mvc.perform(get("/reports").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("reports"));
        }

        @Test
        void adminIndividualBalancePageRenders() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");

                mvc.perform(get("/balance/" + rafiId).cookie(admin))
                                .andExpect(status().isOk())
                                .andExpect(view().name("balance-detail"))
                                .andExpect(model().attributeExists("dash"))
                                .andExpect(model().attribute("isAdminView", true));
        }

        @Test
        void adminCanRecordDepositAndExpenseThroughForms() throws Exception {
                Cookie[] session = loginAs("admin", "admin123");
                long rafiId = userIdOf(session, "rafi");

                mvc.perform(post("/deposits").cookie(session)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-01-10")
                                .param("amount", "500.50")
                                .param("paymentMethod", "CASH")
                                .param("note", "web test"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/deposits"))
                                .andExpect(flash().attributeExists("success"));

                mvc.perform(post("/expenses").cookie(session)
                                .param("kind", "BAZAR")
                                .param("date", "2026-01-10")
                                .param("amount", "125.25")
                                .param("category", "Rice"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/expenses"))
                                .andExpect(flash().attributeExists("success"));
        }

        @Test
        void invalidDepositShowsErrorInsteadOfCrashing() throws Exception {
                Cookie[] session = loginAs("admin", "admin123");
                long rafiId = userIdOf(session, "rafi");

                mvc.perform(post("/deposits").cookie(session)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-01-10")
                                .param("amount", "0"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/deposits"))
                                .andExpect(flash().attributeExists("error"));
        }

        @Test
        void deactivatingYourselfEndsTheSession() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                Cookie[] member = loginAs("rafi", "member123");

                // a plain member may not deactivate anyone
                mvc.perform(post("/deactivate/" + userIdOf(admin, "nusrat")).cookie(member))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"));

                // a throwaway manager (admin-level) so the seeded accounts stay intact
                mvc.perform(post("/members").cookie(admin)
                                .param("username", "leaver")
                                .param("password", "leaver-secure-2026")
                                .param("fullName", "Leaving Manager")
                                .param("role", "MANAGER"))
                                .andExpect(redirectedUrl("/members"));
                long selfId = userIdOf(admin, "leaver");
                Cookie[] self = loginAs("leaver", "leaver-secure-2026");

                // deactivating the signed-in account signs it out immediately
                MvcResult result = mvc.perform(post("/deactivate/" + selfId).cookie(self))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login?deactivated"))
                                .andReturn();
                assertNull(result.getRequest().getSession(false), "session must be invalidated");

                // the deactivated account can no longer sign in
                mvc.perform(post("/login")
                                .param("username", "leaver")
                                .param("password", "leaver-secure-2026"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));

                // clean up through the REST API (hard delete also removes meals/tx)
                mvc.perform(delete("/api/members/" + selfId).cookie(admin))
                                .andExpect(status().isOk());
        }

        @Test
        void deactivatedMemberCanBeReactivated() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long nusratId = userIdOf(admin, "nusrat");
                Cookie[] nusrat = loginAs("nusrat", "member123");

                // a member may not reactivate anyone
                mvc.perform(post("/reactivate/" + nusratId).cookie(nusrat))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"));

                // admin deactivates -> the account cannot sign in
                mvc.perform(post("/deactivate/" + nusratId).cookie(admin))
                                .andExpect(redirectedUrl("/members"))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(post("/login").param("username", "nusrat").param("password", "member123"))
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));

                // reactivate -> the account signs in again
                mvc.perform(post("/reactivate/" + nusratId).cookie(admin))
                                .andExpect(redirectedUrl("/members"))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(post("/login").param("username", "nusrat").param("password", "member123"))
                                .andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void reactivatingAnActiveAccountShowsAnError() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");

                mvc.perform(post("/reactivate/" + rafiId).cookie(admin))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/members"))
                                .andExpect(flash().attributeExists("error"));
        }

        @Test
        void restApiReactivatesAMember() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long sakibId = userIdOf(admin, "sakib");

                mvc.perform(patch("/api/members/" + sakibId + "/deactivate").cookie(admin))
                                .andExpect(status().isOk());
                mvc.perform(patch("/api/members/" + sakibId + "/activate").cookie(admin))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("reactivated")));

                mvc.perform(post("/login").param("username", "sakib").param("password", "member123"))
                                .andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void memberCanRecordOwnMealButNotSomeoneElses() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                long otherId = userIdOf(admin, "nusrat");
                Cookie[] rafi = loginAs("rafi", "member123");

                // own record is accepted
                mvc.perform(post("/meals").cookie(rafi)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-01-05")
                                .param("breakfast", "1").param("lunch", "2").param("dinner", "1"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/meals"))
                                .andExpect(flash().attribute("success", "Meal record saved."));

                // recording for another member is refused with a clear message
                mvc.perform(post("/meals").cookie(rafi)
                                .param("memberId", String.valueOf(otherId))
                                .param("date", "2026-01-05")
                                .param("lunch", "3"))
                                .andExpect(redirectedUrl("/meals"))
                                .andExpect(flash().attribute("error", "You can only record your own meals."));

                // only admins may delete a meal row
                String mealJson = mvc.perform(get("/api/meals").param("month", "2026-01").cookie(admin))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                long mealId = Long.parseLong(mealJson.split("\"id\":")[1].split(",")[0].trim());
                mvc.perform(post("/meals/" + mealId + "/delete").cookie(rafi))
                                .andExpect(redirectedUrl("/dashboard"));
                mvc.perform(post("/meals/" + mealId + "/delete").cookie(admin)
                                .param("month", "2026-01"))
                                .andExpect(redirectedUrl("/meals?month=2026-01"));
        }

        @Test
        void adminCanCreateAMemberThroughTheForm() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long createdId = -1;
                try {
                        mvc.perform(post("/members").cookie(admin)
                                        .param("username", "formuser")
                                        .param("password", "secure-secret-2026")
                                        .param("fullName", "Form User")
                                        .param("roomNo", "D-404")
                                        .param("role", "MEMBER"))
                                        .andExpect(redirectedUrl("/members"))
                                        .andExpect(flash().attributeExists("success"));
                        createdId = userIdOf(admin, "formuser");

                        // the new account can sign in and lands on the member dashboard
                        mvc.perform(post("/login").param("username", "formuser").param("password", "secure-secret-2026"))
                                        .andExpect(redirectedUrl("/dashboard"));

                        // a duplicate username is rejected without crashing the page
                        mvc.perform(post("/members").cookie(admin)
                                        .param("username", "formuser")
                                        .param("password", "secure-secret-2026")
                                        .param("fullName", "Duplicate"))
                                        .andExpect(redirectedUrl("/members"))
                                        .andExpect(flash().attributeExists("error"));
                } finally {
                        if (createdId > 0) {
                                mvc.perform(delete("/api/members/" + createdId).cookie(admin));
                        }
                }
        }

        // ------------------------------------------------------------------
        // Model contents (the pages get the data they render)
        // ------------------------------------------------------------------

        @Test
        void mealsPageModelIsRoleAware() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                mvc.perform(get("/meals").param("month", "2026-01").cookie(admin))
                                .andExpect(model().attribute("month", "2026-01"))
                                .andExpect(model().attribute("admin", true))
                                .andExpect(model().attributeExists("members", "mealRows", "today"))
                                .andExpect(model().attribute("activePage", "meals"));

                Cookie[] rafi = loginAs("rafi", "member123");
                mvc.perform(get("/meals").param("month", "2026-01").cookie(rafi))
                                .andExpect(model().attribute("admin", false))
                                .andExpect(model().attributeExists("mealRows"))
                                .andExpect(model().attributeDoesNotExist("members"));
        }

        @Test
        void reportPageExposesOnlyTheViewersOwnRowToMembers() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                Cookie[] rafi = loginAs("rafi", "member123");

                // admin: whole report, no single "my row"
                mvc.perform(get("/reports").cookie(admin))
                                .andExpect(model().attribute("admin", true))
                                .andExpect(model().attributeExists("report"));

                // member: report kept, plus exactly their own row
                MvcResult memberReport = mvc.perform(get("/reports").cookie(rafi))
                                .andExpect(model().attribute("admin", false))
                                .andExpect(model().attributeExists("report", "myRow"))
                                .andReturn();
                var myRow = memberReport.getModelAndView().getModel().get("myRow");
                assertFalse(myRow == null, "member must get their own report row");
                assertEquals(rafiId, ((com.smartmeal.dto.ReportResponse.MemberBalanceRow) myRow).memberId(),
                                "the member row must belong to the signed-in user");
        }

        @Test
        void balancesPageListsEveryMemberAndTheReport() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                mvc.perform(get("/balances").cookie(admin))
                                .andExpect(model().attributeExists("report", "members", "month"))
                                .andExpect(model().attribute("activePage", "balances"))
                                .andExpect(content().string(containsString("Rafiul Islam")));
        }

        // ------------------------------------------------------------------
        // member pages and role isolation
        // ------------------------------------------------------------------

        @Test
        void memberSeesMemberDashboard() throws Exception {
                Cookie[] session = loginAs("rafi", "member123");

                mvc.perform(get("/dashboard").cookie(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("member/dashboard"))
                                .andExpect(model().attributeExists("dash"))
                                .andExpect(content().string(containsString("My meal dashboard")))
                                .andExpect(content().string(containsString("Your balance")));
        }

        @Test
        void memberCannotOpenAdminPages() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                Cookie[] session = loginAs("rafi", "member123");

                mvc.perform(get("/admin/dashboard").cookie(session))
                                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"));
                mvc.perform(get("/members").cookie(session))
                                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"));
                mvc.perform(get("/balances").cookie(session))
                                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"));
                mvc.perform(post("/deactivate/" + rafiId).cookie(session))
                                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void memberCanSeeOwnBalanceButNotSomeoneElse() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                long otherId = userIdOf(admin, "nusrat");
                Cookie[] session = loginAs("rafi", "member123");

                mvc.perform(get("/balance/" + rafiId).cookie(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("balance-detail"));

                mvc.perform(get("/balance/" + otherId).cookie(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("error/403"));
        }

        @Test
        void memberBalanceRedirectPointsToOwnStatement() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                Cookie[] session = loginAs("rafi", "member123");

                mvc.perform(get("/my-balance").cookie(session))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/balance/" + rafiId));
        }

        @Test
        void memberCanOpenReadOnlyPages() throws Exception {
                Cookie[] session = loginAs("rafi", "member123");

                mvc.perform(get("/meals").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("meals"));
                mvc.perform(get("/deposits").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("deposits"));
                mvc.perform(get("/expenses").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("expenses"));
                mvc.perform(get("/reports").cookie(session))
                                .andExpect(status().isOk()).andExpect(view().name("reports"));
        }

        // ------------------------------------------------------------------
        // month handling
        // ------------------------------------------------------------------

        @Test
        void invalidMonthFallsBackToCurrentMonth() throws Exception {
                Cookie[] session = loginAs("admin", "admin123");

                mvc.perform(get("/reports").param("month", "not-a-month").cookie(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("reports"));
        }

        @Test
        void emptyMonthReportRenders() throws Exception {
                Cookie[] session = loginAs("admin", "admin123");

                mvc.perform(get("/dashboard").param("month", "2001-01").cookie(session))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Super Admin Dashboard")));
        }

        // ------------------------------------------------------------------
        // REST API must stay alive next to the web layer
        // ------------------------------------------------------------------

        @Test
        void restApiStillResponds() throws Exception {
                mvc.perform(get("/api/auth/ping"))
                                .andExpect(status().isOk())
                                .andExpect(content().string("Smart Meal API is running"));
        }

        @Test
        void restErrorsStayJson() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                mvc.perform(get("/api/members/9999").cookie(admin))
                                .andExpect(status().isNotFound())
                                .andExpect(content().contentTypeCompatibleWith("application/json"))
                                .andExpect(jsonPath("$.status").value(404));
        }

        @Test
        void unknownPageGetsHtmlErrorPageNotJson() throws Exception {
                // in the running app this renders templates/error/404.html; MockMvc does not
                // dispatch the error forward, so assert the contract that matters here:
                // a browser request gets a real 404 and no JSON error body.
                MockHttpServletResponse response = mvc.perform(get("/no-such-page").header("Accept", "text/html"))
                                .andExpect(status().isNotFound())
                                .andReturn().getResponse();
                String body = response.getContentAsString();
                assertFalse(body.contains("\"type\"") || body.contains("\"status\""),
                                "a page request must not get the JSON error body: " + body);
        }

        // ------------------------------------------------------------------
        // password change + admin reset
        // ------------------------------------------------------------------

        @Test
        void memberCanChangeOwnPassword() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                mvc.perform(post("/members").cookie(admin)
                                .param("username", "pwuser1")
                                .param("password", "first-password-1")
                                .param("fullName", "Password User One")
                                .param("role", "MEMBER"))
                                .andExpect(redirectedUrl("/members"));

                Cookie[] member = loginAs("pwuser1", "first-password-1");
                mvc.perform(get("/change-password").cookie(member))
                                .andExpect(status().isOk())
                                .andExpect(view().name("change-password"));

                mvc.perform(post("/change-password").cookie(member)
                                .param("currentPassword", "first-password-1")
                                .param("newPassword", "pw22")
                                .param("confirmPassword", "pw22"))
                                .andExpect(redirectedUrl("/dashboard"))
                                .andExpect(flash().attributeExists("success"));

                // old password no longer works, new one does
                mvc.perform(post("/login")
                                .param("username", "pwuser1")
                                .param("password", "first-password-1"))
                                .andExpect(redirectedUrl("/login"));
                loginAs("pwuser1", "pw22");
        }

        @Test
        void changePasswordRejectsWrongCurrentPassword() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                mvc.perform(post("/members").cookie(admin)
                                .param("username", "pwuser2")
                                .param("password", "first-password-1")
                                .param("fullName", "Password User Two")
                                .param("role", "MEMBER"))
                                .andExpect(redirectedUrl("/members"));

                Cookie[] member = loginAs("pwuser2", "first-password-1");
                mvc.perform(post("/change-password").cookie(member)
                                .param("currentPassword", "not-the-password")
                                .param("newPassword", "second-password-2")
                                .param("confirmPassword", "second-password-2"))
                                .andExpect(redirectedUrl("/change-password"))
                                .andExpect(flash().attributeExists("error"));

                // password is unchanged
                loginAs("pwuser2", "first-password-1");
        }

        @Test
        void adminCanResetMemberPassword() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                mvc.perform(post("/members").cookie(admin)
                                .param("username", "pwuser3")
                                .param("password", "first-password-1")
                                .param("fullName", "Password User Three")
                                .param("role", "MEMBER"))
                                .andExpect(redirectedUrl("/members"));
                long memberId = userIdOf(admin, "pwuser3");

                mvc.perform(post("/members/reset-password").cookie(admin)
                                .param("memberId", String.valueOf(memberId))
                                .param("newPassword", "pw99"))
                                .andExpect(redirectedUrl("/members"))
                                .andExpect(flash().attributeExists("success"));

                loginAs("pwuser3", "pw99");
        }

        @Test
        void memberCannotResetPasswords() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                mvc.perform(post("/members").cookie(admin)
                                .param("username", "pwuser4")
                                .param("password", "first-password-1")
                                .param("fullName", "Password User Four")
                                .param("role", "MEMBER"))
                                .andExpect(redirectedUrl("/members"));
                long memberId = userIdOf(admin, "pwuser4");

                Cookie[] member = loginAs("pwuser4", "first-password-1");
                mvc.perform(post("/members/reset-password").cookie(member)
                                .param("memberId", String.valueOf(memberId))
                                .param("newPassword", "hacked-password-9"))
                                .andExpect(redirectedUrl("/dashboard"));

                // password is unchanged
                loginAs("pwuser4", "first-password-1");
        }

        // ------------------------------------------------------------------
        // deleting wrong entries + month isolation
        // ------------------------------------------------------------------

        /** Delete-form id from the table row that shows the given amount. */
        private long deleteIdForAmount(String html, String prefix, String amount) {
                for (String row : html.split("<tr")) {
                        if (row.contains(amount)) {
                                java.util.regex.Matcher m = java.util.regex.Pattern
                                                .compile(prefix + "/(\\d+)/delete").matcher(row);
                                if (m.find()) {
                                        return Long.parseLong(m.group(1));
                                }
                        }
                }
                throw new IllegalStateException("No delete form for amount " + amount);
        }

        @Test
        void adminCanDeleteDepositAndExpenseEntries() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");

                mvc.perform(post("/deposits").cookie(admin)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-02-10")
                                .param("amount", "777.77")
                                .param("paymentMethod", "CASH"))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(post("/expenses").cookie(admin)
                                .param("kind", "BAZAR")
                                .param("date", "2026-02-10")
                                .param("amount", "333.33")
                                .param("category", "Wrong entry"))
                                .andExpect(flash().attributeExists("success"));

                String depositsPage = mvc.perform(get("/deposits").param("month", "2026-02").cookie(admin))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(depositsPage.contains("777.77"));
                long depositId = deleteIdForAmount(depositsPage, "/deposits", "777.77");

                String expensesPage = mvc.perform(get("/expenses").param("month", "2026-02").cookie(admin))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(expensesPage.contains("333.33"));
                long expenseId = deleteIdForAmount(expensesPage, "/expenses", "333.33");

                // a plain member may not delete entries
                Cookie[] member = loginAs("rafi", "member123");
                mvc.perform(post("/expenses/" + expenseId + "/delete").cookie(member))
                                .andExpect(redirectedUrl("/dashboard"));

                mvc.perform(post("/deposits/" + depositId + "/delete").cookie(admin)
                                .param("month", "2026-02"))
                                .andExpect(redirectedUrl("/deposits?month=2026-02"))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(post("/expenses/" + expenseId + "/delete").cookie(admin)
                                .param("month", "2026-02"))
                                .andExpect(redirectedUrl("/expenses?month=2026-02"))
                                .andExpect(flash().attributeExists("success"));

                String depositsAfter = mvc.perform(get("/deposits").param("month", "2026-02").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(depositsAfter.contains("777.77"));
                String expensesAfter = mvc.perform(get("/expenses").param("month", "2026-02").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(expensesAfter.contains("333.33"));
        }

        @Test
        void otherMonthsDoNotShowThisMonthsData() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                mvc.perform(post("/deposits").cookie(admin)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-03-15")
                                .param("amount", "999.99")
                                .param("paymentMethod", "CASH"))
                                .andExpect(flash().attributeExists("success"));

                String march = mvc.perform(get("/deposits").param("month", "2026-03").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(march.contains("999.99"));
                String april = mvc.perform(get("/deposits").param("month", "2026-04").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(april.contains("999.99"));
        }

        @Test
        void textReportDownloadsAsFile() throws Exception {
                // anonymous users are sent to login
                mvc.perform(get("/reports/text").param("month", "2026-10"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login"));

                Cookie[] admin = loginAs("admin", "admin123");
                mvc.perform(get("/reports/text").param("month", "2026-10").cookie(admin))
                                .andExpect(status().isOk())
                                .andExpect(header().string("Content-Disposition",
                                                org.hamcrest.Matchers.containsString(
                                                                "attachment; filename=\"meal-manager-report-2026-10.txt\"")))
                                .andExpect(content().string(containsString("Monthly Report")));
        }

        @Test
        void pdfReportDownloadsAsFile() throws Exception {
                mvc.perform(get("/reports/pdf").param("month", "2026-10"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/login"));

                Cookie[] admin = loginAs("admin", "admin123");
                byte[] pdf = mvc.perform(get("/reports/pdf").param("month", "2026-10").cookie(admin))
                                .andExpect(status().isOk())
                                .andExpect(content().contentTypeCompatibleWith("application/pdf"))
                                .andExpect(header().string("Content-Disposition",
                                                org.hamcrest.Matchers.containsString(
                                                                "attachment; filename=\"meal-manager-report-2026-10.pdf\"")))
                                .andReturn().getResponse().getContentAsByteArray();
                org.junit.jupiter.api.Assertions.assertTrue(pdf.length > 1000);
                org.junit.jupiter.api.Assertions.assertEquals("%PDF",
                                new String(pdf, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
        }

        // ------------------------------------------------------------------
        // multi-manager: registration, approval, mess isolation
        // ------------------------------------------------------------------

        /** Registers a manager applicant and returns the pending request id. */
        private long registerApplicant(Cookie[] admin, String username, String fullName) throws Exception {
                mvc.perform(post("/register")
                                .param("fullName", fullName)
                                .param("username", username)
                                .param("password", "manager-pass-1")
                                .param("confirmPassword", "manager-pass-1")
                                .param("phone", "01712345678")
                                .param("messName", fullName + " Mess"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/register/done"));
                mvc.perform(get("/register/done"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Waiting for approval")))
                                .andExpect(content().string(containsString("Back to login page")));
                String page = mvc.perform(get("/admin/registrations").cookie(admin))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString(username)))
                                .andReturn().getResponse().getContentAsString();
                String marker = "/admin/registrations/";
                int at = page.indexOf(marker);
                int end = at + marker.length();
                while (end < page.length() && Character.isDigit(page.charAt(end))) {
                        end++;
                }
                return Long.parseLong(page.substring(at + marker.length(), end));
        }

        @Test
        void managerCannotLoginBeforeApprovalAndGetsEmptyMessAfter() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long requestId = registerApplicant(admin, "newmanager1", "New Manager One");

                // not approved yet: sign-in must fail
                mvc.perform(post("/login")
                                .param("username", "newmanager1")
                                .param("password", "manager-pass-1"))
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));

                // duplicate username cannot register again
                mvc.perform(post("/register")
                                .param("fullName", "Copy Cat")
                                .param("username", "newmanager1")
                                .param("password", "manager-pass-1")
                                .param("confirmPassword", "manager-pass-1"))
                                .andExpect(redirectedUrl("/register"))
                                .andExpect(flash().attributeExists("error"));

                mvc.perform(post("/admin/registrations/" + requestId + "/approve").cookie(admin))
                                .andExpect(redirectedUrl("/admin/registrations"))
                                .andExpect(flash().attributeExists("success"));

                // now the manager signs in to a brand-new empty mess
                Cookie[] manager = loginAs("newmanager1", "manager-pass-1");
                mvc.perform(get("/dashboard").cookie(manager))
                                .andExpect(status().isOk())
                                .andExpect(view().name("admin/dashboard"))
                                .andExpect(content().string(containsString("New Manager One Mess")))
                                .andExpect(content().string(containsString("MANAGER")));
                String membersPage = mvc.perform(get("/members").cookie(manager))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(membersPage.contains("Rafiul Islam"),
                        "new manager must not see the super admin's members");
                org.junit.jupiter.api.Assertions.assertFalse(membersPage.contains("Nusrat Jahan"),
                        "new manager must not see the super admin's members");
                String reportPage = mvc.perform(get("/reports").cookie(manager))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(reportPage.contains("Rafiul Islam"),
                        "new manager's report must not contain another mess's members");
        }

        @Test
        void managersCannotSeeOrTouchEachOthersMess() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                long requestId = registerApplicant(admin, "newmanager2", "New Manager Two");
                mvc.perform(post("/admin/registrations/" + requestId + "/approve").cookie(admin))
                                .andExpect(flash().attributeExists("success"));
                Cookie[] manager = loginAs("newmanager2", "manager-pass-1");

                // manager adds a member to their own mess
                mvc.perform(post("/members").cookie(manager)
                                .param("username", "manager2member")
                                .param("password", "member-pass-1")
                                .param("fullName", "Manager Two Member")
                                .param("role", "MEMBER"))
                                .andExpect(flash().attributeExists("success"));

                // super admin does not see that member; manager does
                String adminMembers = mvc.perform(get("/members").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(adminMembers.contains("Manager Two Member"),
                        "super admin's member list must not contain another mess's member");
                String managerMembers = mvc.perform(get("/members").cookie(manager))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(managerMembers.contains("Manager Two Member"));

                // manager cannot open the balance of the super admin's member
                mvc.perform(get("/balance/" + rafiId).cookie(manager))
                                .andExpect(view().name("error/403"));

                // manager cannot record meals or deposits for another mess's member
                mvc.perform(post("/meals").cookie(manager)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-01-05")
                                .param("lunch", "1"))
                                .andExpect(flash().attributeExists("error"));
                mvc.perform(post("/deposits").cookie(manager)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-01-05")
                                .param("amount", "500"))
                                .andExpect(flash().attributeExists("error"));

                // manager cannot reset another mess member's password
                mvc.perform(post("/members/reset-password").cookie(manager)
                                .param("memberId", String.valueOf(rafiId))
                                .param("newPassword", "hacked-pass-1"))
                                .andExpect(flash().attributeExists("error"));

                // only the super admin sees the approval panel
                mvc.perform(get("/admin/registrations").cookie(manager))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void rejectedRegistrationIsRemovedAndCannotLogin() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long requestId = registerApplicant(admin, "rejectedmanager", "Rejected Manager");

                mvc.perform(post("/admin/registrations/" + requestId + "/reject").cookie(admin))
                                .andExpect(redirectedUrl("/admin/registrations"))
                                .andExpect(flash().attributeExists("success"));

                String page = mvc.perform(get("/admin/registrations").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(page.contains("rejectedmanager"),
                        "rejected application must be gone");
                mvc.perform(post("/login")
                                .param("username", "rejectedmanager")
                                .param("password", "manager-pass-1"))
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));
        }

        @Test
        void subscriptionExpiryDeactivateExtendAndRemove() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long requestId = registerApplicant(admin, "submanager", "Sub Manager");
                mvc.perform(post("/admin/registrations/" + requestId + "/approve").cookie(admin))
                                .andExpect(flash().attributeExists("success"));

                // managers page lists the new manager with an Active subscription
                String page = mvc.perform(get("/admin/managers").param("q", "submanager").cookie(admin))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Sub Manager")))
                                .andExpect(content().string(containsString("Active")))
                                .andReturn().getResponse().getContentAsString();
                String marker = "/admin/managers/";
                int at = page.indexOf(marker);
                int end = at + marker.length();
                while (end < page.length() && Character.isDigit(page.charAt(end))) {
                        end++;
                }
                long managerId = Long.parseLong(page.substring(at + marker.length(), end));

                Cookie[] manager = loginAs("submanager", "manager-pass-1");
                mvc.perform(get("/dashboard").cookie(manager)).andExpect(status().isOk());

                // deactivate: manager can no longer sign in, data preserved
                mvc.perform(post("/admin/managers/" + managerId + "/deactivate").cookie(admin))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(post("/login")
                                .param("username", "submanager")
                                .param("password", "manager-pass-1"))
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));

                // extend reactivates and adds a month
                mvc.perform(post("/admin/managers/" + managerId + "/extend").cookie(admin))
                                .andExpect(flash().attributeExists("success"));
                loginAs("submanager", "manager-pass-1");

                // remove: account is gone for good
                mvc.perform(post("/admin/managers/" + managerId + "/remove").cookie(admin))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(post("/login")
                                .param("username", "submanager")
                                .param("password", "manager-pass-1"))
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));
                String after = mvc.perform(get("/admin/managers").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertFalse(after.contains("submanager"),
                        "removed manager must disappear from the list");

                // only the super admin can open the managers page
                Cookie[] member = loginAs("rafi", "member123");
                mvc.perform(get("/admin/managers").cookie(member))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void superAdminResetsManagerPassword() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long requestId = registerApplicant(admin, "resetmanager", "Reset Manager");
                mvc.perform(post("/admin/registrations/" + requestId + "/approve").cookie(admin))
                                .andExpect(flash().attributeExists("success"));

                String page = mvc.perform(get("/admin/managers").param("q", "resetmanager").cookie(admin))
                                .andExpect(content().string(containsString("Reset a manager password")))
                                .andReturn().getResponse().getContentAsString();
                String marker = "/admin/managers/";
                int at = page.indexOf(marker);
                int end = page.indexOf("/extend", at);
                long managerId = Long.parseLong(page.substring(at + marker.length(), end));

                mvc.perform(post("/admin/managers/reset-password").cookie(admin)
                                .param("managerId", String.valueOf(managerId))
                                .param("newPassword", "new-pass-99"))
                                .andExpect(flash().attributeExists("success"));

                // old password no longer works, new one does
                mvc.perform(post("/login")
                                .param("username", "resetmanager")
                                .param("password", "manager-pass-1"))
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));
                loginAs("resetmanager", "new-pass-99");

                // a manager cannot reset another manager's password
                Cookie[] manager = loginAs("resetmanager", "new-pass-99");
                mvc.perform(post("/admin/managers/reset-password").cookie(manager)
                                .param("managerId", String.valueOf(managerId))
                                .param("newPassword", "hacked-pass"))
                                .andExpect(redirectedUrl("/dashboard"));
                loginAs("resetmanager", "new-pass-99");
        }

        @Test
        void superAdminSearchesManagers() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long requestId = registerApplicant(admin, "searchmanager", "Searchable Person");
                mvc.perform(post("/admin/registrations/" + requestId + "/approve").cookie(admin))
                                .andExpect(flash().attributeExists("success"));

                // partial name search finds only the matching manager
                String found = mvc.perform(get("/admin/managers").param("q", "searchable").cookie(admin))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(found.contains("searchmanager"));
                org.junit.jupiter.api.Assertions.assertFalse(found.contains("resetmanager"),
                        "non-matching managers must be filtered out");

                // mobile search works too, unknown text finds nobody
                mvc.perform(get("/admin/managers").param("q", "01712345678").cookie(admin))
                                .andExpect(content().string(containsString("searchmanager")));
                mvc.perform(get("/admin/managers").param("q", "zzzz-nobody").cookie(admin))
                                .andExpect(content().string(containsString("No manager found")));
        }

        @Test
        void paymentHistoryAndExpiringSoon() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long requestId = registerApplicant(admin, "paymanager", "Pay Manager");
                mvc.perform(post("/admin/registrations/" + requestId + "/approve").cookie(admin)
                                .param("amount", "300"))
                                .andExpect(flash().attributeExists("success"));

                // approval records the first subscription
                String history = mvc.perform(get("/admin/payments").cookie(admin))
                                .andExpect(status().isOk())
                                .andExpect(view().name("admin/payments"))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(history.contains("paymanager"));
                org.junit.jupiter.api.Assertions.assertTrue(history.contains("First subscription"));
                org.junit.jupiter.api.Assertions.assertTrue(history.contains("300.00"),
                        "first subscription amount recorded at approval");

                // extend with an amount records a renewal payment
                String page = mvc.perform(get("/admin/managers").param("q", "paymanager").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                String marker = "/admin/managers/";
                int at = page.indexOf(marker);
                int end = page.indexOf("/extend", at);
                long managerId = Long.parseLong(page.substring(at + marker.length(), end));
                mvc.perform(post("/admin/managers/" + managerId + "/extend").cookie(admin)
                                .param("amount", "500"))
                                .andExpect(flash().attributeExists("success"));
                String after = mvc.perform(get("/admin/payments").param("q", "paymanager").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(after.contains("Renewal"));
                org.junit.jupiter.api.Assertions.assertTrue(after.contains("500.00"));
                mvc.perform(get("/admin/payments").param("q", "zzzz-nobody").cookie(admin))
                                .andExpect(content().string(containsString("No payment found")));

                // expiring within 7 days shows on the super admin dashboard
                var manager = userRepository.findByUsernameIgnoreCase("paymanager").orElseThrow();
                manager.setSubscriptionEndsAt(java.time.LocalDate.now().plusDays(3));
                userRepository.save(manager);
                String dashboard = mvc.perform(get("/dashboard").cookie(admin))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(dashboard.contains("Expiring soon"));
                org.junit.jupiter.api.Assertions.assertTrue(dashboard.contains("Pay Manager"));

                // only the super admin can open payments
                Cookie[] member = loginAs("rafi", "member123");
                mvc.perform(get("/admin/payments").cookie(member))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void bulkMealAndEditDepositExpense() throws Exception {
                Cookie[] admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");

                // bulk: one click sets the same meal for every active member
                mvc.perform(post("/meals/all").cookie(admin)
                                .param("date", "2025-02-10")
                                .param("breakfast", "1").param("lunch", "1").param("dinner", "1"))
                                .andExpect(flash().attributeExists("success"));
                String mealsPage = mvc.perform(get("/meals").param("month", "2025-02").cookie(admin))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();
                org.junit.jupiter.api.Assertions.assertTrue(mealsPage.contains("Set meal for all members"));
                org.junit.jupiter.api.Assertions.assertFalse(mealsPage.contains("/delete"),
                        "meal delete button removed; edit by re-saving");
                org.junit.jupiter.api.Assertions.assertTrue(mealsPage.contains("/meals?edit="),
                        "meal edit button present");
                String mealMarker = "/meals?edit=";
                int mealAt = mealsPage.indexOf(mealMarker);
                int mealEnd = mealAt + mealMarker.length();
                while (mealEnd < mealsPage.length()
                                && Character.isDigit(mealsPage.charAt(mealEnd))) {
                        mealEnd++;
                }
                long editMealId = Long.parseLong(
                                mealsPage.substring(mealAt + mealMarker.length(), mealEnd));
                mvc.perform(get("/meals").param("month", "2025-02")
                                .param("edit", String.valueOf(editMealId)).cookie(admin))
                                .andExpect(content().string(containsString("Edit meal record")));
                // several members got a record that day
                int rows = mealsPage.split("2025-02-10").length - 1;
                org.junit.jupiter.api.Assertions.assertTrue(rows >= 3,
                        "bulk meal should create rows for multiple members, got " + rows);

                // deposit edit: create 111, edit to 222
                mvc.perform(post("/deposits").cookie(admin)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2025-02-11")
                                .param("amount", "111")
                                .param("paymentMethod", "CASH"))
                                .andExpect(flash().attributeExists("success"));
                String depositsPage = mvc.perform(get("/deposits").param("month", "2025-02").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                String depMarker = "/deposits?edit=";
                int depAt = depositsPage.indexOf(depMarker);
                org.junit.jupiter.api.Assertions.assertTrue(depAt >= 0, "edit link present");
                int depEnd = depAt + depMarker.length();
                while (depEnd < depositsPage.length()
                                && Character.isDigit(depositsPage.charAt(depEnd))) {
                        depEnd++;
                }
                long depositId = Long.parseLong(
                                depositsPage.substring(depAt + depMarker.length(), depEnd));
                mvc.perform(get("/deposits").param("month", "2025-02")
                                .param("edit", String.valueOf(depositId)).cookie(admin))
                                .andExpect(content().string(containsString("Edit deposit")));
                mvc.perform(post("/deposits/" + depositId + "/edit").cookie(admin)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2025-02-11")
                                .param("amount", "222")
                                .param("paymentMethod", "BKASH")
                                .param("month", "2025-02"))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(get("/deposits").param("month", "2025-02").cookie(admin))
                                .andExpect(content().string(containsString("222")));

                // expense edit: create 333, edit to 444
                mvc.perform(post("/expenses").cookie(admin)
                                .param("kind", "BAZAR")
                                .param("date", "2025-02-12")
                                .param("amount", "333")
                                .param("category", "Groceries"))
                                .andExpect(flash().attributeExists("success"));
                String expensesPage = mvc.perform(get("/expenses").param("month", "2025-02").cookie(admin))
                                .andReturn().getResponse().getContentAsString();
                String expMarker = "/expenses?edit=";
                int expAt = expensesPage.indexOf(expMarker);
                org.junit.jupiter.api.Assertions.assertTrue(expAt >= 0, "edit link present");
                int expEnd = expAt + expMarker.length();
                while (expEnd < expensesPage.length()
                                && Character.isDigit(expensesPage.charAt(expEnd))) {
                        expEnd++;
                }
                long expenseId = Long.parseLong(
                                expensesPage.substring(expAt + expMarker.length(), expEnd));
                mvc.perform(post("/expenses/" + expenseId + "/edit").cookie(admin)
                                .param("kind", "BAZAR")
                                .param("date", "2025-02-12")
                                .param("amount", "444")
                                .param("category", "Groceries")
                                .param("month", "2025-02"))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(get("/expenses").param("month", "2025-02").cookie(admin))
                                .andExpect(content().string(containsString("444")));

                // dashboard member balances sorted with total due
                Cookie[] manager = loginAs("manager", "member123");
                mvc.perform(get("/admin/dashboard").cookie(manager))
                                .andExpect(content().string(containsString("Total due")));
        }
}
