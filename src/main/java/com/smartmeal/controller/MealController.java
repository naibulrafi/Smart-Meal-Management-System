package com.smartmeal.controller;

import com.smartmeal.dto.ActionResult;
import com.smartmeal.dto.MealRequest;
import com.smartmeal.dto.MealResponse;
import com.smartmeal.service.MealAccountService;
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
            @RequestParam(required = false) Long memberId) {
        return mealAccountService.listMeals(month, memberId);
    }

    @GetMapping("/today")
    public List<MealResponse> today() {
        return mealAccountService.todayMeals();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MealResponse save(@Valid @RequestBody MealRequest request) {
        return mealAccountService.saveMeal(request);
    }

    @DeleteMapping("/{id}")
    public ActionResult delete(@PathVariable Long id) {
        mealAccountService.deleteMeal(id);
        return ActionResult.done("Meal record deleted", 1);
    }
}
