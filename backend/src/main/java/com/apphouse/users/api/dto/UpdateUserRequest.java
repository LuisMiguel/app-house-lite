package com.apphouse.users.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code PATCH /api/v1/users/{id}}. Exige versión y al menos uno de nombre o apellidos.
 */
public record UpdateUserRequest(
        @Size(max = 120) @Pattern(regexp = "\\S.*", flags = Pattern.Flag.DOTALL) String firstName,
        @Size(max = 200) @Pattern(regexp = "\\S.*", flags = Pattern.Flag.DOTALL) String lastName,
        @NotNull @Min(0) Integer version) {

    @AssertTrue(message = "firstName or lastName is required")
    public boolean isAtLeastOneNamePresent() {
        return firstName != null || lastName != null;
    }
}
