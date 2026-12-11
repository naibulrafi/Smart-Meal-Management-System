package com.smartmeal.controller;

import com.smartmeal.dto.ActionResult;
import com.smartmeal.dto.MemberRequest;
import com.smartmeal.dto.UserResponse;
import com.smartmeal.service.AuthService;
import jakarta.servlet.http.HttpSession;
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
    public List<UserResponse> list(@RequestParam(required = false) String month, HttpSession session) {
        return authService.listMembers(month, SessionUser.requireMessOwnerId(session));
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id, @RequestParam(required = false) String month,
            HttpSession session) {
        return authService.getMember(id, month, SessionUser.requireMessOwnerId(session));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody MemberRequest request, HttpSession session) {
        return authService.createMember(request, SessionUser.requireMessOwnerId(session));
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody MemberRequest request,
            HttpSession session) {
        return authService.updateMember(id, request, SessionUser.requireMessOwnerId(session));
    }

    @DeleteMapping("/{id}")
    public ActionResult delete(@PathVariable Long id, HttpSession session) {
        authService.deleteMember(id, SessionUser.requireMessOwnerId(session));
        return ActionResult.done("Member deleted", 1);
    }

    @PatchMapping("/{id}/deactivate")
    public ActionResult deactivate(@PathVariable Long id, HttpSession session) {
        authService.deactivateMember(id, SessionUser.requireMessOwnerId(session));
        return ActionResult.done("Member deactivated (history kept)", 1);
    }

    @PatchMapping("/{id}/activate")
    public ActionResult activate(@PathVariable Long id, HttpSession session) {
        authService.activateMember(id, SessionUser.requireMessOwnerId(session));
        return ActionResult.done("Member reactivated", 1);
    }

    @PostMapping("/announce")
    public ActionResult announce(@Valid @RequestBody com.smartmeal.dto.AnnouncementRequest request,
            HttpSession session) {
        int sent = authService.broadcast(request.message(), SessionUser.requireMessOwnerId(session));
        return ActionResult.done("Announcement sent to " + sent + " members", sent);
    }
}
