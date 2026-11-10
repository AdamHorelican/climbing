package dk.horelican.climbing.config;

import dk.horelican.climbing.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the first admin from env vars at startup. If this throws, the app does not start. */
@Component public class AdminBootstrap implements ApplicationRunner
{

  private final UserService userService;
  private final String adminUsername;
  private final String adminPassword;

  public AdminBootstrap(UserService userService, @Value("${ADMIN_USERNAME:}") String adminUsername,
      @Value("${ADMIN_PASSWORD:}") String adminPassword)
  {
    this.userService = userService;
    this.adminUsername = adminUsername;
    this.adminPassword = adminPassword;
  }

  @Override public void run(ApplicationArguments args)
  {
    userService.createAdminIfMissing(adminUsername, adminPassword);
  }

}
