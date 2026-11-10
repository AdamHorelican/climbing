package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceImplTest
{

  private final AppUserRepository appUserRepository = mock(AppUserRepository.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final UserServiceImpl userService = new UserServiceImpl(appUserRepository, passwordEncoder);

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

  @Test void isActiveReflectsTheStoredUser()
  {
    AppUser active = new AppUser("active", "hash", Role.MEMBER);
    AppUser inactive = new AppUser("inactive", "hash", Role.MEMBER);
    inactive.deactivate();
    when(appUserRepository.findByUsername("active")).thenReturn(Optional.of(active));
    when(appUserRepository.findByUsername("inactive")).thenReturn(Optional.of(inactive));
    when(appUserRepository.findByUsername("unknown")).thenReturn(Optional.empty());

    assertThat(userService.isActive("active")).isTrue();
    assertThat(userService.isActive("inactive")).isFalse();
    assertThat(userService.isActive("unknown")).isFalse();
  }

}
