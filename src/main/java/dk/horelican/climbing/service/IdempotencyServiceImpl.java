package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.IdempotencyKey;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.repository.AppUserRepository;
import dk.horelican.climbing.repository.IdempotencyKeyRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Service public class IdempotencyServiceImpl implements IdempotencyService
{

  private static final Duration KEY_LIFETIME = Duration.ofHours(24);

  private final AppUserRepository appUserRepository;
  private final IdempotencyKeyRepository idempotencyKeyRepository;

  public IdempotencyServiceImpl(AppUserRepository appUserRepository,
      IdempotencyKeyRepository idempotencyKeyRepository)
  {
    this.appUserRepository = appUserRepository;
    this.idempotencyKeyRepository = idempotencyKeyRepository;
  }

  // MANDATORY: must run inside the caller's transaction, otherwise the resource and its key could be committed apart.
  @Override @Transactional(propagation = Propagation.MANDATORY) public IdempotentResult execute(String adminUsername,
      UUID idempotencyKey, IdempotentResource resourceType, String requestFingerprint, Supplier<Long> create)
  {
    // Locking the admin's own row makes two requests from the same admin run one after the other. A double tap on
    // bad Wi-Fi then sees the first request's committed key instead of creating a second resource.
    AppUser admin = appUserRepository.findByUsernameForUpdate(adminUsername).orElseThrow(UserNotFoundException::new);
    idempotencyKeyRepository.deleteCreatedBefore(Instant.now().minus(KEY_LIFETIME));

    Optional<IdempotencyKey> earlier = idempotencyKeyRepository.findByAdminIdAndIdempotencyKey(admin.getId(),
        idempotencyKey);
    if (earlier.isPresent())
    {
      if (!earlier.get().matches(resourceType, requestFingerprint))
      {
        throw new IdempotencyKeyReusedException();
      }
      return new IdempotentResult(earlier.get().getResourceId(), earlier.get().getResponseStatus(), true);
    }

    Long resourceId = create.get();
    int status = HttpStatus.CREATED.value();
    idempotencyKeyRepository.save(new IdempotencyKey(idempotencyKey, admin.getId(), resourceType, resourceId,
        requestFingerprint, status));
    return new IdempotentResult(resourceId, status, false);
  }

}
