package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Role;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserService
{

  /**
   * Creates the first admin if no admin exists yet. Does nothing if one exists, so changing the values later has
   * no effect. Throws IllegalStateException if no admin exists and a value is missing.
   */
  void createAdminIfMissing(String username, String password);

  /** The user's current role, or empty if the user does not exist or is deactivated. */
  Optional<Role> findActiveRole(String username);

  /** All users, sorted by username. */
  List<AppUser> findAll();

  /** Throws UserNotFoundException if there is no such user. */
  AppUser findById(Long id);

  /** Throws UserNotFoundException if there is no such user. */
  AppUser findByUsername(String username);

  /**
   * Creates a MEMBER. Idempotent per admin and key: repeating a request with the same key returns the original result
   * instead of creating a second user. Throws IdempotencyKeyReusedException if the key was used for another username,
   * UsernameTakenException if the username exists.
   */
  CreateResult<AppUser> createMember(String adminUsername, UUID idempotencyKey, String username, String password);

  /**
   * Deactivates a user; deactivating an already deactivated user changes nothing. Throws UserNotFoundException for an
   * unknown id and CannotDeactivateSelfException if the admin targets their own account.
   */
  void deactivate(String adminUsername, Long id);

  /** Sets a new password (stored as a BCrypt hash). Throws UserNotFoundException for an unknown id. */
  void setPassword(Long id, String password);

}
