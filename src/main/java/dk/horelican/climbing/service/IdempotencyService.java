package dk.horelican.climbing.service;

import dk.horelican.climbing.model.IdempotentResource;

import java.util.UUID;
import java.util.function.Supplier;

/** Makes "create" requests safe to retry on bad Wi-Fi: one Idempotency-Key creates at most one resource. */
public interface IdempotencyService
{

  /**
   * Runs {@code create} at most once per user and key, inside the caller's transaction (so the new row and its key
   * are committed together). If the key was used before for the same request, returns that result without running
   * {@code create}. Throws IdempotencyKeyReusedException if the key was used for a different request.
   *
   * @param username           the logged-in user making the request (keys are scoped per user)
   * @param requestFingerprint describes the request content, e.g. "username=anna"; never include secrets or private
   *                           text in plain form (hash it instead)
   * @param create             creates the resource and returns its id
   */
  IdempotentResult execute(String username, UUID idempotencyKey, IdempotentResource resourceType,
      String requestFingerprint, Supplier<Long> create);

}
