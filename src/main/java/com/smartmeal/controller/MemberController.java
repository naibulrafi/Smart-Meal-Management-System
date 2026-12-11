package com.smartmeal.controller;

import com.smartmeal.dto.ActionResult;
import com.smartmeal.dto.MemberRequest;
import com.smartmeal.dto.UserResponse;
import com.smartmeal.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Member management (admin screens).
 *
 * <pre>
 *   GET    /api/members?month=2026-11      list members with balances
 *   GET    /api/members/{id}?month=...     one member
 *   POST   /api/members                    add member
 *   PUT    /api/members/{id}               update member
 *   DELETE /api/members/{id}               delete member (+ meals, transactions)
 *   PATCH  /api/members/{id}/deactivate    soft delete
 *   PATCH  /api/members/{id}/activate      undo a soft delete
 *   POST   /api/members/announce           broadcast message (Notifiable)
 * </pre>
 */
@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final AuthService authService;

    public MemberController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public List<UserResponse> list(@RequestParam(required = false) String month) {
        return authService.listMembers(month);
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id, @RequestParam(required = false) String month) {
        return authService.getMember(id, month);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody MemberRequest request) {
        return authService.createMember(request);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody MemberRequest request) {
        return authService.updateMember(id, request);
    }

    @DeleteMapping("/{id}")
    public ActionResult delete(@PathVariable Long id) {
        authService.deleteMember(id);
        return ActionResult.done("Member deleted", 1);
    }

    @PatchMapping("/{id}/deactivate")
    public ActionResult deactivate(@PathVariable Long id) {
        authService.deactivateMember(id);
        return ActionResult.done("Member deactivated (history kept)", 1);
    }

    @PatchMapping("/{id}/activate")
    public ActionResult activate(@PathVariable Long id) {
        authService.activateMember(id);
        return ActionResult.done("Member reactivated", 1);
    }

    @PostMapping("/announce")
    public ActionResult announce(@Valid @RequestBody com.smartmeal.dto.AnnouncementRequest request) {
        int sent = authService.broadcast(request.message());
        return ActionResult.done("Announcement sent to " + sent + " members", sent);
    }
}
