package com.smartmeal.controller;

import com.smartmeal.dto.ActionResult;
import com.smartmeal.dto.MealRequest;
import com.smartmeal.dto.MealResponse;
import com.smartmeal.service.MealAccountService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Daily meal management (breakfast / lunch / dinner).
 *
 * <pre>
 *   GET    /api/meals?month=2026-11&amp;memberId=3
 *   GET    /api/meals/today
 *   POST   /api/meals        add or replace one member's meals for one day
 *   DELETE /api/meals/{id}
 * </pre>
 */
@RestController
@RequestMapping("/api/meals")
public class MealController {

    private final MealAccountService mealAccountService;

    public MealController(MealAccountService mealAccountService) {
        this.mealAccountService = mealAccountService;
    }

    @GetMapping
    public List<MealResponse> list(@RequestParam(required = false) String month,
            @RequestParam(required = false) Long memberId, HttpSession session) {
        return mealAccountService.listMeals(month, memberId, SessionUser.requireMessOwnerId(session));
    }

    @GetMapping("/today")
    public List<MealResponse> today(HttpSession session) {
        return mealAccountService.todayMeals(SessionUser.requireMessOwnerId(session));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MealResponse save(@Valid @RequestBody MealRequest request, HttpSession session) {
        return mealAccountService.saveMeal(request, SessionUser.requireMessOwnerId(session));
    }

    @DeleteMapping("/{id}")
    public ActionResult delete(@PathVariable Long id, HttpSession session) {
        mealAccountService.deleteMeal(id, SessionUser.requireMessOwnerId(session));
        return ActionResult.done("Meal record deleted", 1);
    }
}
