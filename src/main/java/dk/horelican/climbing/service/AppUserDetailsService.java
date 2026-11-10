package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.repository.AppUserRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lets Spring Security's form login check username and password against app_user. */
@Service public class AppUserDetailsService implements UserDetailsService
{

  private final AppUserRepository appUserRepository;

  public AppUserDetailsService(AppUserRepository appUserRepository)
  {
    this.appUserRepository = appUserRepository;
  }

  @Override @Transactional(readOnly = true) public UserDetails loadUserByUsername(String username)
  {
    AppUser user = appUserRepository.findByUsername(username)
        .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    return User.withUsername(user.getUsername())
        .password(user.getPasswordHash())
        .roles(user.getRole().name())
        .disabled(!user.isActive())
        .build();
  }

}
