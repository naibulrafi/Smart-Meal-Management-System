package com.smartmeal.watch;

import com.smartmeal.dto.MemberRequest;
import com.smartmeal.entity.UserEntity;
import com.smartmeal.repository.UserRepository;
import com.smartmeal.service.AuthService;
import com.smartmeal.service.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An expired manager subscription locks the manager AND their members out
 * automatically, until the super admin extends it.
 */
@SpringBootTest
class SubscriptionExpiryTest {

    @Autowired
    RegistrationService registrations;
    @Autowired
    AuthService auth;
    @Autowired
    UserRepository users;

    @Test
    void expiredSubscriptionBlocksManagerAndMembers() {
        registrations.register("Expiry Manager", "expirymanager", "manager-pass-1",
                "01712345678", "Expiry Mess");
        Long requestId = registrations.pendingRequests().stream()
                .filter(r -> r.getUsername().equals("expirymanager"))
                .findFirst().orElseThrow().getId();
        UserEntity manager = registrations.approve(requestId);
        assertTrue(manager.getSubscriptionEndsAt().isAfter(LocalDate.now()),
                "approval grants one month");

        auth.createMember(new MemberRequest("expirymember", "member-pass-1",
                "Expiry Member", null, null, "MEMBER"), manager.getId());
        auth.login("expirymanager", "manager-pass-1");
        auth.login("expirymember", "member-pass-1");

        manager.setSubscriptionEndsAt(LocalDate.now().minusDays(1));
        users.save(manager);

        IllegalArgumentException managerError = assertThrows(IllegalArgumentException.class,
                () -> auth.login("expirymanager", "manager-pass-1"));
        assertTrue(managerError.getMessage().contains("subscription has expired"));
        IllegalArgumentException memberError = assertThrows(IllegalArgumentException.class,
                () -> auth.login("expirymember", "member-pass-1"));
        assertTrue(memberError.getMessage().contains("subscription has expired"));
    }
}
