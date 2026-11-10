package dk.horelican.climbing.service;

/**
 * A created resource and the status to answer with. For a retried request (replayed = true) this is the resource from
 * the first request and its stored status, so the client sees the original response again.
 */
public record CreateResult<T>(T resource, int status, boolean replayed)
{
}
