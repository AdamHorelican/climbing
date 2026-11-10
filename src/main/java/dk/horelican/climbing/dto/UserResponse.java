package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.Role;

import java.time.Instant;

/** A user as the admin sees it. Deliberately has no password or hash field. */
public record UserResponse(Long id, String username, Role role, boolean active, Instant createdAt)
{
}
