package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.IdempotencyKey;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import dk.horelican.climbing.repository.IdempotencyKeyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IdempotencyServiceImplTest
{

  private static final UUID KEY = UUID.randomUUID();
  private static final Long ADMIN_ID = 1L;

  private final AppUserRepository appUserRepository = mock(AppUserRepository.class);
  private final IdempotencyKeyRepository idempotencyKeyRepository = mock(IdempotencyKeyRepository.class);
  private final IdempotencyServiceImpl idempotencyService = new IdempotencyServiceImpl(appUserRepository,
      idempotencyKeyRepository);

  private final AtomicInteger createCalls = new AtomicInteger();
  private final Supplier<Long> create = () -> {
    createCalls.incrementAndGet();
    return 42L;
  };

  @BeforeEach void givenAdmin()
  {
    AppUser admin = new AppUser("admin", "hash", Role.ADMIN);
    ReflectionTestUtils.setField(admin, "id", ADMIN_ID);
    when(appUserRepository.findByUsernameForUpdate("admin")).thenReturn(Optional.of(admin));
  }

  @Test void newKeyRunsCreateOnceAndRemembersTheRequest()
  {
    when(idempotencyKeyRepository.findByAdminIdAndIdempotencyKey(ADMIN_ID, KEY)).thenReturn(Optional.empty());

    IdempotentResult result = idempotencyService.execute("admin", KEY, IdempotentResource.ROUTE, "fp", create);

    assertThat(result).isEqualTo(new IdempotentResult(42L, 201, false));
    assertThat(createCalls).hasValue(1);
    ArgumentCaptor<IdempotencyKey> saved = ArgumentCaptor.forClass(IdempotencyKey.class);
    verify(idempotencyKeyRepository).save(saved.capture());
    assertThat(saved.getValue().getIdempotencyKey()).isEqualTo(KEY);
    assertThat(saved.getValue().getAdminId()).isEqualTo(ADMIN_ID);
    assertThat(saved.getValue().getResourceType()).isEqualTo(IdempotentResource.ROUTE);
    assertThat(saved.getValue().getResourceId()).isEqualTo(42L);
    assertThat(saved.getValue().getRequestFingerprint()).isEqualTo("fp");
    assertThat(saved.getValue().getResponseStatus()).isEqualTo(201);
  }

  @Test void knownKeyWithSameRequestReturnsStoredResultWithoutCreating()
  {
    givenStoredKey(IdempotentResource.ROUTE, "fp", 7L);

    IdempotentResult result = idempotencyService.execute("admin", KEY, IdempotentResource.ROUTE, "fp", create);

    assertThat(result).isEqualTo(new IdempotentResult(7L, 201, true));
    assertThat(createCalls).hasValue(0);
    verify(idempotencyKeyRepository, never()).save(any());
  }

  @Test void knownKeyWithDifferentFingerprintIsRejected()
  {
    givenStoredKey(IdempotentResource.ROUTE, "fp", 7L);

    assertThatThrownBy(() -> idempotencyService.execute("admin", KEY, IdempotentResource.ROUTE, "other", create))
        .isInstanceOf(IdempotencyKeyReusedException.class);
    assertThat(createCalls).hasValue(0);
  }

  @Test void knownKeyForAnotherResourceTypeIsRejected()
  {
    givenStoredKey(IdempotentResource.USER, "fp", 7L);

    assertThatThrownBy(() -> idempotencyService.execute("admin", KEY, IdempotentResource.ROUTE, "fp", create))
        .isInstanceOf(IdempotencyKeyReusedException.class);
    assertThat(createCalls).hasValue(0);
  }

  @Test void expiredKeysAreDeletedBeforeLookingUp()
  {
    when(idempotencyKeyRepository.findByAdminIdAndIdempotencyKey(ADMIN_ID, KEY)).thenReturn(Optional.empty());
    Instant before = Instant.now();

    idempotencyService.execute("admin", KEY, IdempotentResource.ROUTE, "fp", create);

    ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
    verify(idempotencyKeyRepository).deleteCreatedBefore(cutoff.capture());
    assertThat(cutoff.getValue()).isBetween(before.minusSeconds(24 * 3600 + 5), before.minusSeconds(24 * 3600 - 5));
  }

  private void givenStoredKey(IdempotentResource type, String fingerprint, Long resourceId)
  {
    when(idempotencyKeyRepository.findByAdminIdAndIdempotencyKey(ADMIN_ID, KEY))
        .thenReturn(Optional.of(new IdempotencyKey(KEY, ADMIN_ID, type, resourceId, fingerprint, 201)));
  }

}
