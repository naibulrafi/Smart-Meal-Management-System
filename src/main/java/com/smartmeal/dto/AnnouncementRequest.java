package com.smartmeal.dto;

import jakarta.validation.constraints.NotBlank;

/** A message to broadcast to members / managers (Notifiable interface demo). */
public record AnnouncementRequest(
                @NotBlank(message = "Message must not be empty") String message) {
}
