package dk.horelican.climbing.model;

/** What an idempotency key created. Stored as text in idempotency_key.resource_type. */
public enum IdempotentResource
{
  USER, ROUTE, ATTEMPT
}
