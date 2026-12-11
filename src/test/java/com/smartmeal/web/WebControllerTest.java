package com.smartmeal.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.mock.web.MockHttpSession;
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
// Tests use the servlet container session (MockHttpSession); production
// keeps database-backed sessions via spring.session.store-type=jdbc.
@TestPropertySource(properties = "spring.session.store-type=none")
class WebControllerTest {

        @Autowired
        private MockMvc mvc;

        // ------------------------------------------------------------------
        // helpers
        // ------------------------------------------------------------------

        /** Signs in through the real login form and returns the session. */
        private MockHttpSession loginAs(String username, String password) throws Exception {
                MvcResult result = mvc.perform(post("/login")
                                .param("username", username)
                                .param("password", password))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"))
                                .andReturn();
                return (MockHttpSession) result.getRequest().getSession(false);
        }

        /** Looks the seeded user id up through the REST API (no hard-coded ids). */
        private long userIdOf(MockHttpSession adminSession, String username) throws Exception {
                String json = mvc.perform(get("/api/members").session(adminSession))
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
                MockHttpSession session = loginAs("admin", "admin123");
                mvc.perform(post("/logout").session(session))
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
                MockHttpSession session = loginAs("admin", "admin123");

                mvc.perform(get("/dashboard").session(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("admin/dashboard"))
                                .andExpect(model().attributeExists("report", "members", "todayMeals"))
                                .andExpect(content().string(containsString("Admin dashboard")))
                                .andExpect(content().string(containsString("Member balances")));
        }

        @Test
        void adminCanOpenEveryManagementPage() throws Exception {
                MockHttpSession session = loginAs("admin", "admin123");

                mvc.perform(get("/members").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("members"));
                mvc.perform(get("/meals").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("meals"));
                mvc.perform(get("/deposits").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("deposits"));
                mvc.perform(get("/expenses").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("expenses"));
                mvc.perform(get("/balances").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("balances"));
                mvc.perform(get("/reports").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("reports"));
        }

        @Test
        void adminIndividualBalancePageRenders() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");

                mvc.perform(get("/balance/" + rafiId).session(admin))
                                .andExpect(status().isOk())
                                .andExpect(view().name("balance-detail"))
                                .andExpect(model().attributeExists("dash"))
                                .andExpect(model().attribute("isAdminView", true));
        }

        @Test
        void adminCanRecordDepositAndExpenseThroughForms() throws Exception {
                MockHttpSession session = loginAs("admin", "admin123");
                long rafiId = userIdOf(session, "rafi");

                mvc.perform(post("/deposits").session(session)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-01-10")
                                .param("amount", "500.50")
                                .param("paymentMethod", "CASH")
                                .param("note", "web test"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/deposits"))
                                .andExpect(flash().attributeExists("success"));

                mvc.perform(post("/expenses").session(session)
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
                MockHttpSession session = loginAs("admin", "admin123");
                long rafiId = userIdOf(session, "rafi");

                mvc.perform(post("/deposits").session(session)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-01-10")
                                .param("amount", "0"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/deposits"))
                                .andExpect(flash().attributeExists("error"));
        }

        @Test
        void deactivatingYourselfEndsTheSession() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                MockHttpSession member = loginAs("rafi", "member123");

                // a plain member may not deactivate anyone
                mvc.perform(post("/deactivate/" + userIdOf(admin, "nusrat")).session(member))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"));

                // a throwaway manager (admin-level) so the seeded accounts stay intact
                mvc.perform(post("/members").session(admin)
                                .param("username", "leaver")
                                .param("password", "leaver-secure-2026")
                                .param("fullName", "Leaving Manager")
                                .param("role", "MANAGER"))
                                .andExpect(redirectedUrl("/members"));
                long selfId = userIdOf(admin, "leaver");
                MockHttpSession self = loginAs("leaver", "leaver-secure-2026");

                // deactivating the signed-in account signs it out immediately
                MvcResult result = mvc.perform(post("/deactivate/" + selfId).session(self))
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
                mvc.perform(delete("/api/members/" + selfId).session(admin))
                                .andExpect(status().isOk());
        }

        @Test
        void deactivatedMemberCanBeReactivated() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long nusratId = userIdOf(admin, "nusrat");
                MockHttpSession nusrat = loginAs("nusrat", "member123");

                // a member may not reactivate anyone
                mvc.perform(post("/reactivate/" + nusratId).session(nusrat))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/dashboard"));

                // admin deactivates -> the account cannot sign in
                mvc.perform(post("/deactivate/" + nusratId).session(admin))
                                .andExpect(redirectedUrl("/members"))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(post("/login").param("username", "nusrat").param("password", "member123"))
                                .andExpect(redirectedUrl("/login"))
                                .andExpect(flash().attributeExists("error"));

                // reactivate -> the account signs in again
                mvc.perform(post("/reactivate/" + nusratId).session(admin))
                                .andExpect(redirectedUrl("/members"))
                                .andExpect(flash().attributeExists("success"));
                mvc.perform(post("/login").param("username", "nusrat").param("password", "member123"))
                                .andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void reactivatingAnActiveAccountShowsAnError() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");

                mvc.perform(post("/reactivate/" + rafiId).session(admin))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/members"))
                                .andExpect(flash().attributeExists("error"));
        }

        @Test
        void restApiReactivatesAMember() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long sakibId = userIdOf(admin, "sakib");

                mvc.perform(patch("/api/members/" + sakibId + "/deactivate"))
                                .andExpect(status().isOk());
                mvc.perform(patch("/api/members/" + sakibId + "/activate"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("reactivated")));

                mvc.perform(post("/login").param("username", "sakib").param("password", "member123"))
                                .andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void memberCanRecordOwnMealButNotSomeoneElses() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                long otherId = userIdOf(admin, "nusrat");
                MockHttpSession rafi = loginAs("rafi", "member123");

                // own record is accepted
                mvc.perform(post("/meals").session(rafi)
                                .param("memberId", String.valueOf(rafiId))
                                .param("date", "2026-01-05")
                                .param("breakfast", "1").param("lunch", "2").param("dinner", "1"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/meals"))
                                .andExpect(flash().attribute("success", "Meal record saved."));

                // recording for another member is refused with a clear message
                mvc.perform(post("/meals").session(rafi)
                                .param("memberId", String.valueOf(otherId))
                                .param("date", "2026-01-05")
                                .param("lunch", "3"))
                                .andExpect(redirectedUrl("/meals"))
                                .andExpect(flash().attribute("error", "You can only record your own meals."));

                // only admins may delete a meal row
                String mealJson = mvc.perform(get("/api/meals").param("month", "2026-01").session(admin))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                long mealId = Long.parseLong(mealJson.split("\"id\":")[1].split(",")[0].trim());
                mvc.perform(post("/meals/" + mealId + "/delete").session(rafi))
                                .andExpect(redirectedUrl("/dashboard"));
                mvc.perform(post("/meals/" + mealId + "/delete").session(admin))
                                .andExpect(redirectedUrl("/meals"));
        }

        @Test
        void adminCanCreateAMemberThroughTheForm() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long createdId = -1;
                try {
                        mvc.perform(post("/members").session(admin)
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
                        mvc.perform(post("/members").session(admin)
                                        .param("username", "formuser")
                                        .param("password", "secure-secret-2026")
                                        .param("fullName", "Duplicate"))
                                        .andExpect(redirectedUrl("/members"))
                                        .andExpect(flash().attributeExists("error"));
                } finally {
                        if (createdId > 0) {
                                mvc.perform(delete("/api/members/" + createdId).session(admin));
                        }
                }
        }

        // ------------------------------------------------------------------
        // Model contents (the pages get the data they render)
        // ------------------------------------------------------------------

        @Test
        void mealsPageModelIsRoleAware() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                mvc.perform(get("/meals").param("month", "2026-01").session(admin))
                                .andExpect(model().attribute("month", "2026-01"))
                                .andExpect(model().attribute("admin", true))
                                .andExpect(model().attributeExists("members", "mealRows", "today"))
                                .andExpect(model().attribute("activePage", "meals"));

                MockHttpSession rafi = loginAs("rafi", "member123");
                mvc.perform(get("/meals").param("month", "2026-01").session(rafi))
                                .andExpect(model().attribute("admin", false))
                                .andExpect(model().attributeExists("mealRows"))
                                .andExpect(model().attributeDoesNotExist("members"));
        }

        @Test
        void reportPageExposesOnlyTheViewersOwnRowToMembers() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                MockHttpSession rafi = loginAs("rafi", "member123");

                // admin: whole report, no single "my row"
                mvc.perform(get("/reports").session(admin))
                                .andExpect(model().attribute("admin", true))
                                .andExpect(model().attributeExists("report"));

                // member: report kept, plus exactly their own row
                MvcResult memberReport = mvc.perform(get("/reports").session(rafi))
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
                MockHttpSession admin = loginAs("admin", "admin123");
                mvc.perform(get("/balances").session(admin))
                                .andExpect(model().attributeExists("report", "members", "month"))
                                .andExpect(model().attribute("activePage", "balances"))
                                .andExpect(content().string(containsString("Rafiul Islam")));
        }

        // ------------------------------------------------------------------
        // member pages and role isolation
        // ------------------------------------------------------------------

        @Test
        void memberSeesMemberDashboard() throws Exception {
                MockHttpSession session = loginAs("rafi", "member123");

                mvc.perform(get("/dashboard").session(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("member/dashboard"))
                                .andExpect(model().attributeExists("dash"))
                                .andExpect(content().string(containsString("My meal dashboard")))
                                .andExpect(content().string(containsString("Your balance")));
        }

        @Test
        void memberCannotOpenAdminPages() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                MockHttpSession session = loginAs("rafi", "member123");

                mvc.perform(get("/admin/dashboard").session(session))
                                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"));
                mvc.perform(get("/members").session(session))
                                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"));
                mvc.perform(get("/balances").session(session))
                                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"));
                mvc.perform(post("/deactivate/" + rafiId).session(session))
                                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"));
        }

        @Test
        void memberCanSeeOwnBalanceButNotSomeoneElse() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                long otherId = userIdOf(admin, "nusrat");
                MockHttpSession session = loginAs("rafi", "member123");

                mvc.perform(get("/balance/" + rafiId).session(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("balance-detail"));

                mvc.perform(get("/balance/" + otherId).session(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("error/403"));
        }

        @Test
        void memberBalanceRedirectPointsToOwnStatement() throws Exception {
                MockHttpSession admin = loginAs("admin", "admin123");
                long rafiId = userIdOf(admin, "rafi");
                MockHttpSession session = loginAs("rafi", "member123");

                mvc.perform(get("/my-balance").session(session))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/balance/" + rafiId));
        }

        @Test
        void memberCanOpenReadOnlyPages() throws Exception {
                MockHttpSession session = loginAs("rafi", "member123");

                mvc.perform(get("/meals").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("meals"));
                mvc.perform(get("/deposits").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("deposits"));
                mvc.perform(get("/expenses").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("expenses"));
                mvc.perform(get("/reports").session(session))
                                .andExpect(status().isOk()).andExpect(view().name("reports"));
        }

        // ------------------------------------------------------------------
        // month handling
        // ------------------------------------------------------------------

        @Test
        void invalidMonthFallsBackToCurrentMonth() throws Exception {
                MockHttpSession session = loginAs("admin", "admin123");

                mvc.perform(get("/reports").param("month", "not-a-month").session(session))
                                .andExpect(status().isOk())
                                .andExpect(view().name("reports"));
        }

        @Test
        void emptyMonthReportRenders() throws Exception {
                MockHttpSession session = loginAs("admin", "admin123");

                mvc.perform(get("/dashboard").param("month", "2001-01").session(session))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Admin dashboard")));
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
                mvc.perform(get("/api/members/9999"))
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
}
