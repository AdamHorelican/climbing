package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service public class UserServiceImpl implements UserService
{

  private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

  private final AppUserRepository appUserRepository;
  private final IdempotencyService idempotencyService;
  private final PasswordEncoder passwordEncoder;

  public UserServiceImpl(AppUserRepository appUserRepository, IdempotencyService idempotencyService,
      PasswordEncoder passwordEncoder)
  {
    this.appUserRepository = appUserRepository;
    this.idempotencyService = idempotencyService;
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

  @Override @Transactional(readOnly = true) public Optional<Role> findActiveRole(String username)
  {
    return appUserRepository.findByUsername(username).filter(AppUser::isActive).map(AppUser::getRole);
  }

  @Override @Transactional(readOnly = true) public List<AppUser> findAll()
  {
    return appUserRepository.findAllByOrderByUsernameAsc();
  }

  @Override @Transactional(readOnly = true) public AppUser findById(Long id)
  {
    return appUserRepository.findById(id).orElseThrow(UserNotFoundException::new);
  }

  @Override @Transactional(readOnly = true) public AppUser findByUsername(String username)
  {
    return appUserRepository.findByUsername(username).orElseThrow(UserNotFoundException::new);
  }

  @Override @Transactional public CreateResult<AppUser> createMember(String adminUsername, UUID idempotencyKey,
      String username, String password)
  {
    // The fingerprint is only the username: a retry with another password is still the same request, and the
    // password must never be stored anywhere outside its hash.
    IdempotentResult result = idempotencyService.execute(adminUsername, idempotencyKey, IdempotentResource.USER,
        "username=" + username, () -> {
          if (appUserRepository.existsByUsername(username))
          {
            throw new UsernameTakenException();
          }
          AppUser member = new AppUser(username, passwordEncoder.encode(password), Role.MEMBER);
          log.info("Admin '{}' created member '{}'", adminUsername, username);
          return appUserRepository.save(member).getId();
        });
    return new CreateResult<>(findById(result.resourceId()), result.status(), result.replayed());
  }

  @Override @Transactional public void deactivate(String adminUsername, Long id)
  {
    AppUser target = findById(id);
    AppUser admin = findByUsername(adminUsername);
    if (target.getId().equals(admin.getId()))
    {
      throw new CannotDeactivateSelfException();
    }
    target.deactivate();
    log.info("Admin '{}' deactivated user '{}'", adminUsername, target.getUsername());
  }

  @Override @Transactional public void setPassword(Long id, String password)
  {
    AppUser user = findById(id);
    user.changePasswordHash(passwordEncoder.encode(password));
    log.info("Password changed for user '{}'", user.getUsername());
  }

  private static boolean isBlank(String value)
  {
    return value == null || value.isBlank();
  }

}
