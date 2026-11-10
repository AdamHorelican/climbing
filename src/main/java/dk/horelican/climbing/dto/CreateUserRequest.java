package dk.horelican.climbing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Only username and password: there is no role or active field, so a client cannot choose them. The role is always
 * MEMBER, and unknown JSON fields such as "role" are ignored.
 */
public record CreateUserRequest(
    @NotNull(message = "is required")
    @Pattern(regexp = "^[a-z0-9._-]{3,30}$", message = "must be 3-30 characters: lowercase letters, digits, . - _")
    String username,
    @NotNull(message = "is required")
    // BCrypt only uses the first 72 bytes and Spring Security rejects longer input, so cap it here (400, not 500).
    @Size(min = 3, max = 72, message = "must be 3-72 characters")
    String password)
{
}
