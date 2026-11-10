package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;

/**
 * The created member and the status to answer with. For a retried request (replayed = true) this is the user from
 * the first request and its stored status, so the client sees exactly the original response.
 */
public record CreateMemberResult(AppUser user, int status, boolean replayed)
{
}
