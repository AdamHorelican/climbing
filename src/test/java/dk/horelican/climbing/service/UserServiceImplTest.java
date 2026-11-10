package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.IdempotencyKey;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import dk.horelican.climbing.repository.IdempotencyKeyRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceImplTest
{

  private static final UUID KEY = UUID.randomUUID();

  private final AppUserRepository appUserRepository = mock(AppUserRepository.class);
  private final IdempotencyKeyRepository idempotencyKeyRepository = mock(IdempotencyKeyRepository.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final UserServiceImpl userService = new UserServiceImpl(appUserRepository, idempotencyKeyRepository,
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

  @Test void createMemberSavesMemberWithHashedPasswordAndRemembersKey()
  {
    AppUser admin = givenAdmin();
    when(appUserRepository.existsByUsername("anna")).thenReturn(false);
    when(passwordEncoder.encode("secret")).thenReturn("hashed-secret");
    when(appUserRepository.save(any(AppUser.class))).thenAnswer(call -> withId(call.getArgument(0), 7L));

    CreateMemberResult result = userService.createMember("admin", KEY, "anna", "secret");

    assertThat(result.replayed()).isFalse();
    assertThat(result.status()).isEqualTo(201);
    assertThat(result.user().getRole()).isEqualTo(Role.MEMBER);
    assertThat(result.user().getPasswordHash()).isEqualTo("hashed-secret");
    ArgumentCaptor<IdempotencyKey> key = ArgumentCaptor.forClass(IdempotencyKey.class);
    verify(idempotencyKeyRepository).save(key.capture());
    assertThat(key.getValue().getIdempotencyKey()).isEqualTo(KEY);
    assertThat(key.getValue().getAdminId()).isEqualTo(admin.getId());
    assertThat(key.getValue().getCreatedUserId()).isEqualTo(7L);
    assertThat(key.getValue().getResponseStatus()).isEqualTo(201);
  }

  @Test void createMemberWithKnownKeyReturnsOriginalResultWithoutCreating()
  {
    AppUser admin = givenAdmin();
    AppUser anna = user(7L, "anna", Role.MEMBER);
    when(idempotencyKeyRepository.findByAdminIdAndIdempotencyKey(admin.getId(), KEY))
        .thenReturn(Optional.of(new IdempotencyKey(KEY, admin.getId(), 7L, 201)));
    when(appUserRepository.findById(7L)).thenReturn(Optional.of(anna));

    CreateMemberResult result = userService.createMember("admin", KEY, "anna", "secret");

    assertThat(result.replayed()).isTrue();
    assertThat(result.status()).isEqualTo(201);
    assertThat(result.user()).isSameAs(anna);
    verify(appUserRepository, never()).save(any());
  }

  @Test void createMemberWithKnownKeyButOtherUsernameFails()
  {
    AppUser admin = givenAdmin();
    when(idempotencyKeyRepository.findByAdminIdAndIdempotencyKey(admin.getId(), KEY))
        .thenReturn(Optional.of(new IdempotencyKey(KEY, admin.getId(), 7L, 201)));
    when(appUserRepository.findById(7L)).thenReturn(Optional.of(user(7L, "anna", Role.MEMBER)));

    assertThatThrownBy(() -> userService.createMember("admin", KEY, "bob", "secret"))
        .isInstanceOf(IdempotencyKeyReusedException.class);
    verify(appUserRepository, never()).save(any());
  }

  @Test void createMemberWithTakenUsernameFails()
  {
    givenAdmin();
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

  private AppUser givenAdmin()
  {
    AppUser admin = user(1L, "admin", Role.ADMIN);
    when(appUserRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
    when(appUserRepository.findByUsernameForUpdate("admin")).thenReturn(Optional.of(admin));
    when(idempotencyKeyRepository.findByAdminIdAndIdempotencyKey(any(), any())).thenReturn(Optional.empty());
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
