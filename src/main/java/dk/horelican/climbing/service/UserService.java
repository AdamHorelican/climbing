package dk.horelican.climbing.service;

public interface UserService
{

  /**
   * Creates the first admin if no admin exists yet. Does nothing if one exists, so changing the values later has
   * no effect. Throws IllegalStateException if no admin exists and a value is missing.
   */
  void createAdminIfMissing(String username, String password);

  /** False if the user does not exist or is deactivated. */
  boolean isActive(String username);

}
