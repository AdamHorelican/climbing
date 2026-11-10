package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.IdempotencyKey;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import dk.horelican.climbing.repository.IdempotencyKeyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service public class UserServiceImpl implements UserService
{

  private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);
  private static final Duration IDEMPOTENCY_KEY_LIFETIME = Duration.ofHours(24);

  private final AppUserRepository appUserRepository;
  private final IdempotencyKeyRepository idempotencyKeyRepository;
  private final PasswordEncoder passwordEncoder;

  public UserServiceImpl(AppUserRepository appUserRepository, IdempotencyKeyRepository idempotencyKeyRepository,
      PasswordEncoder passwordEncoder)
  {
    this.appUserRepository = appUserRepository;
    this.idempotencyKeyRepository = idempotencyKeyRepository;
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

  @Override @Transactional public CreateMemberResult createMember(String adminUsername, UUID idempotencyKey,
      String username, String password)
  {
    // Locking the admin's own row makes two requests from the same admin run one after the other. A double tap on
    // bad Wi-Fi then sees the first request's committed key instead of failing on the unique username.
    AppUser admin = appUserRepository.findByUsernameForUpdate(adminUsername).orElseThrow(UserNotFoundException::new);
    idempotencyKeyRepository.deleteCreatedBefore(Instant.now().minus(IDEMPOTENCY_KEY_LIFETIME));

    Optional<IdempotencyKey> earlier = idempotencyKeyRepository.findByAdminIdAndIdempotencyKey(admin.getId(),
        idempotencyKey);
    if (earlier.isPresent())
    {
      AppUser created = findById(earlier.get().getCreatedUserId());
      if (!created.getUsername().equals(username))
      {
        throw new IdempotencyKeyReusedException();
      }
      return new CreateMemberResult(created, earlier.get().getResponseStatus(), true);
    }

    if (appUserRepository.existsByUsername(username))
    {
      throw new UsernameTakenException();
    }
    AppUser member = appUserRepository.save(new AppUser(username, passwordEncoder.encode(password), Role.MEMBER));
    int status = HttpStatus.CREATED.value();
    idempotencyKeyRepository.save(new IdempotencyKey(idempotencyKey, admin.getId(), member.getId(), status));
    log.info("Admin '{}' created member '{}'", adminUsername, username);
    return new CreateMemberResult(member, status, false);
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
