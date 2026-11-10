package dk.horelican.climbing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SetPasswordRequest(
    @NotNull(message = "is required")
    @Size(min = 3, max = 72, message = "must be 3-72 characters")
    String password)
{
}
