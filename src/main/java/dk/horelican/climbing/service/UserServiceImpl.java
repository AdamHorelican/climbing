package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service public class UserServiceImpl implements UserService
{

  private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

  private final AppUserRepository appUserRepository;
  private final PasswordEncoder passwordEncoder;

  public UserServiceImpl(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder)
  {
    this.appUserRepository = appUserRepository;
    this.passwordEncoder = passwordEncoder;
  }

  @Override @Transactional public void createAdminIfMissing(String username, String password)
  {
    if (appUserRepository.existsByRole(Role.ADMIN))
    {
      return;
    }
    if (isBlank(username) || isBlank(password))
    {
      throw new IllegalStateException("No admin exists: set ADMIN_USERNAME and ADMIN_PASSWORD");
    }
    appUserRepository.save(new AppUser(username, passwordEncoder.encode(password), Role.ADMIN));
    log.info("Created admin user '{}'", username);
  }

  @Override @Transactional(readOnly = true) public boolean isActive(String username)
  {
    return appUserRepository.findByUsername(username).map(AppUser::isActive).orElse(false);
  }

  private static boolean isBlank(String value)
  {
    return value == null || value.isBlank();
  }

}
