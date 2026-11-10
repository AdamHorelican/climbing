package dk.horelican.climbing.service;

/** What IdempotencyService decided: the id of the (new or earlier) resource, its status, and whether it is a replay. */
public record IdempotentResult(Long resourceId, int status, boolean replayed)
{
}
