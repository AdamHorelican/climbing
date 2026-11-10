package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.Role;

public record MeResponse(String username, Role role)
{
}
