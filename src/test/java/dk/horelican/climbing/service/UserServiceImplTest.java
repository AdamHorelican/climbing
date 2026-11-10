package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Replays and key reuse are tested in IdempotencyServiceImplTest; here the idempotency service just runs "create".
class UserServiceImplTest
{

  private static final UUID KEY = UUID.randomUUID();

  private final AppUserRepository appUserRepository = mock(AppUserRepository.class);
  private final IdempotencyService idempotencyService = mock(IdempotencyService.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final UserServiceImpl userService = new UserServiceImpl(appUserRepository, idempotencyService,
      passwordEncoder);

  // --- admin bootstrap ---

  @Test void createAdminIfMissingDoesNothingWhenAdminExists()
  {
    when(appUserRepository.existsByRole(Role.ADMIN)).thenReturn(true);

    userService.createAdminIfMissing("", null);

    verify(appUserRepository, never()).save(any());
  }

  @Test void createAdminIfMissingFailsWhenNoAdminAndValuesMissing()
  {
    when(appUserRepository.existsByRole(Role.ADMIN)).thenReturn(false);

    assertThatThrownBy(() -> userService.createAdminIfMissing("admin", " "))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ADMIN_USERNAME and ADMIN_PASSWORD");
    assertThatThrownBy(() -> userService.createAdminIfMissing(null, "secret"))
        .isInstanceOf(IllegalStateException.class);
    verify(appUserRepository, never()).save(any());
  }

  @Test void createAdminIfMissingSavesAdminWithHashedPassword()
  {
    when(appUserRepository.existsByRole(Role.ADMIN)).thenReturn(false);
    when(passwordEncoder.encode("secret")).thenReturn("hashed-secret");

    userService.createAdminIfMissing("adam", "secret");

    ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
    verify(appUserRepository).save(saved.capture());
    assertThat(saved.getValue().getUsername()).isEqualTo("adam");
    assertThat(saved.getValue().getRole()).isEqualTo(Role.ADMIN);
    assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed-secret");
    assertThat(saved.getValue().isActive()).isTrue();
  }

  // --- current role ---

  @Test void findActiveRoleReturnsRoleOnlyForActiveUsers()
  {
    AppUser inactive = user(2L, "inactive", Role.MEMBER);
    inactive.deactivate();
    when(appUserRepository.findByUsername("admin")).thenReturn(Optional.of(user(1L, "admin", Role.ADMIN)));
    when(appUserRepository.findByUsername("inactive")).thenReturn(Optional.of(inactive));
    when(appUserRepository.findByUsername("unknown")).thenReturn(Optional.empty());

    assertThat(userService.findActiveRole("admin")).contains(Role.ADMIN);
    assertThat(userService.findActiveRole("inactive")).isEmpty();
    assertThat(userService.findActiveRole("unknown")).isEmpty();
  }

  // --- create member ---

  @Test void createMemberSavesMemberWithHashedPasswordUnderUsernameFingerprint()
  {
    givenIdempotencyServiceRunsCreate();
    when(appUserRepository.existsByUsername("anna")).thenReturn(false);
    when(passwordEncoder.encode("secret")).thenReturn("hashed-secret");
    when(appUserRepository.save(any(AppUser.class))).thenAnswer(call -> withId(call.getArgument(0), 7L));
    when(appUserRepository.findById(7L)).thenAnswer(call -> Optional.of(user(7L, "anna", Role.MEMBER)));

    CreateResult<AppUser> result = userService.createMember("admin", KEY, "anna", "secret");

    assertThat(result.status()).isEqualTo(201);
    assertThat(result.resource().getId()).isEqualTo(7L);
    ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
    verify(appUserRepository).save(saved.capture());
    assertThat(saved.getValue().getRole()).isEqualTo(Role.MEMBER);
    assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed-secret");
    // The password never becomes part of the stored fingerprint.
    verify(idempotencyService).execute(eq("admin"), eq(KEY), eq(IdempotentResource.USER), eq("username=anna"),
        any());
  }

  @Test void createMemberWithTakenUsernameFails()
  {
    givenIdempotencyServiceRunsCreate();
    when(appUserRepository.existsByUsername("anna")).thenReturn(true);

    assertThatThrownBy(() -> userService.createMember("admin", KEY, "anna", "secret"))
        .isInstanceOf(UsernameTakenException.class);
    verify(appUserRepository, never()).save(any());
  }

  // --- deactivate ---

  @Test void deactivateDeactivatesTheUser()
  {
    givenAdmin();
    AppUser anna = user(7L, "anna", Role.MEMBER);
    when(appUserRepository.findById(7L)).thenReturn(Optional.of(anna));

    userService.deactivate("admin", 7L);

    assertThat(anna.isActive()).isFalse();
  }

  @Test void deactivateAlreadyDeactivatedUserIsAllowed()
  {
    givenAdmin();
    AppUser anna = user(7L, "anna", Role.MEMBER);
    anna.deactivate();
    when(appUserRepository.findById(7L)).thenReturn(Optional.of(anna));

    userService.deactivate("admin", 7L);

    assertThat(anna.isActive()).isFalse();
  }

  @Test void deactivateSelfFails()
  {
    AppUser admin = givenAdmin();
    when(appUserRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

    assertThatThrownBy(() -> userService.deactivate("admin", admin.getId()))
        .isInstanceOf(CannotDeactivateSelfException.class);
    assertThat(admin.isActive()).isTrue();
  }

  @Test void deactivateUnknownUserFails()
  {
    givenAdmin();
    when(appUserRepository.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> userService.deactivate("admin", 99L)).isInstanceOf(UserNotFoundException.class);
  }

  // --- set password ---

  @Test void setPasswordStoresNewHash()
  {
    AppUser anna = user(7L, "anna", Role.MEMBER);
    when(appUserRepository.findById(7L)).thenReturn(Optional.of(anna));
    when(passwordEncoder.encode("new-secret")).thenReturn("hashed-new-secret");

    userService.setPassword(7L, "new-secret");

    assertThat(anna.getPasswordHash()).isEqualTo("hashed-new-secret");
  }

  @Test void setPasswordForUnknownUserFails()
  {
    when(appUserRepository.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> userService.setPassword(99L, "new-secret"))
        .isInstanceOf(UserNotFoundException.class);
  }

  // --- helpers ---

  private void givenIdempotencyServiceRunsCreate()
  {
    when(idempotencyService.execute(any(), any(), any(), any(), any())).thenAnswer(call -> {
      Supplier<Long> create = call.getArgument(4);
      return new IdempotentResult(create.get(), 201, false);
    });
  }

  private AppUser givenAdmin()
  {
    AppUser admin = user(1L, "admin", Role.ADMIN);
    when(appUserRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
    return admin;
  }

  private static AppUser user(Long id, String username, Role role)
  {
    return withId(new AppUser(username, "hash", role), id);
  }

  // The id is normally generated by the database; set it directly for these unit tests.
  private static AppUser withId(AppUser user, Long id)
  {
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }

}
