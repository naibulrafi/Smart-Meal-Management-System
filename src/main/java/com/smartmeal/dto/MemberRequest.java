package com.smartmeal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of "create member" / "update member" requests. */
public record MemberRequest(
                @NotBlank @Size(min = 3, max = 30) String username,
                @Size(min = 12, max = 72, message = "Password must be 12 to 72 characters") String password,
                @NotBlank(message = "Full name is required") String fullName,
                String phone,
                @Pattern(regexp = "^$|[A-Za-z0-9-]{1,10}", message = "Room number looks invalid") String roomNo,
                String role) { // MEMBER (default) or MANAGER
}
