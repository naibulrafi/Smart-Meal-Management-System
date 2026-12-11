package com.smartmeal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Login request body: {@code {"username":"admin","password":"admin123"}}.
 *
 * <p>
 * SYLLABUS ----- DTO pattern: the API never exposes the entity or the domain
 * object directly. A record is an immutable, small data carrier (Java 16+);
 * the annotations are Bean Validation rules that Spring checks automatically.
 * </p>
 */
public record LoginRequest(
                @NotBlank(message = "Username is required") String username,
                @NotBlank(message = "Password is required") @Size(min = 4, max = 72, message = "Password must be at most 72 characters") String password) {
}
