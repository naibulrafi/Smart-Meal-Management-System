package com.smartmeal.watch;

import com.smartmeal.dto.MealRequest;
import com.smartmeal.dto.MealResponse;
import com.smartmeal.dto.ReportResponse;
import com.smartmeal.repository.MealRepository;
import com.smartmeal.repository.TransactionRepository;
import com.smartmeal.repository.UserRepository;
import com.smartmeal.service.AuthService;
import com.smartmeal.service.MealAccountService;
import com.smartmeal.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.smartmeal.dto.ReportResponse.MemberBalanceRow;

/**
 * Regression tests for the two "leaky" deletes found in QA:
 * a deleted meal row must disappear from the list AND the report, and a deleted
 * member must not leave orphan meal rows behind (which inflated the mess
 * total).
 */
@SpringBootTest
class DeleteIntegrityTest {

        @Autowired
        AuthService auth;
        @Autowired
        MealAccountService meals;
        @Autowired
        ReportService reports;
        @Autowired
        UserRepository users;
        @Autowired
        TransactionRepository transactions;
        @Autowired
        MealRepository mealRepository;

        @Test
        void deletedMealLeavesListAndReport() {
                var mim = users.findByUsernameIgnoreCase("mim").orElseThrow();
                Long mimId = mim.getId();
                Long messId = mim.getMessOwnerId();
                String month = YearMonth.now().toString();

                // find an empty day in this month (the seeder fills days 1-20 and yesterday)
                LocalDate day = null;
                for (int d = Math.min(LocalDate.now().getDayOfMonth() - 1, YearMonth.now().lengthOfMonth()); d >= 1; d--) {
                        LocalDate candidate = YearMonth.now().atDay(d);
                        if (mealRepository.findByMemberIdAndMealDate(mimId, candidate).isEmpty()) {
                                day = candidate;
                                break;
                        }
                }
                assumeTrue(day != null, "no empty day left in this month");

                long reportMealsBefore = row(reports.monthlyReport(month, messId), mimId).meals();
                MealResponse saved = meals.saveMeal(new MealRequest(mimId, day, 1, 1, 1, "watch"), messId);
                assertEquals(reportMealsBefore + 3, row(reports.monthlyReport(month, messId), mimId).meals(),
                        "saved meal must be counted");

                meals.deleteMeal(saved.id(), messId);

                long stillListed = meals.listMeals(month, mimId, messId).stream()
                                .filter(r -> r.id().equals(saved.id())).count();
                assertEquals(0, stillListed, "deleted meal must not be listed");
                assertEquals(reportMealsBefore, row(reports.monthlyReport(month, messId), mimId).meals(),
                                "deleted meal must not stay in the report");
        }

        @Test
        void deletingMemberRemovesMealsAndTransactions() {
                var sakib = users.findByUsernameIgnoreCase("sakib").orElseThrow();
                Long sakibId = sakib.getId();
                Long messId = sakib.getMessOwnerId();
                YearMonth month = YearMonth.now();
                assertTrue(mealRepository.sumMealsOfMemberBetween(sakibId, month.atDay(1), month.atEndOfMonth()) > 0,
                                "seed data should give the member meals");

                auth.deleteMember(sakibId, messId);

                assertFalse(users.findById(sakibId).isPresent(), "member row is gone");
                assertEquals(0, mealRepository.sumMealsOfMemberBetween(sakibId, month.atDay(1), month.atEndOfMonth()),
                                "no orphan meals may remain");
                assertEquals(0, transactions.findAll().stream()
                                .filter(t -> sakibId.equals(t.getMemberId())).count(),
                                "no orphan transactions may remain");
                assertTrue(reports.monthlyReport(month.toString(), messId).members().stream()
                                .noneMatch(r -> r.memberId().equals(sakibId)), "deleted member is out of the report");
        }

        private static MemberBalanceRow row(ReportResponse report, Long memberId) {
                return report.members().stream()
                                .filter(r -> r.memberId().equals(memberId))
                                .findFirst()
                                .orElseThrow(() -> new IllegalStateException("member row missing: " + memberId));
        }
}
