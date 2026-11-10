package dk.horelican.climbing.controller;

import dk.horelican.climbing.dto.MeResponse;
import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Who is logged in. The frontend uses the role to decide whether to show admin links. */
@RestController @RequestMapping("/api/v1/me") public class MeController
{

  private final UserService userService;

  public MeController(UserService userService)
  {
    this.userService = userService;
  }

  @GetMapping public MeResponse me(Authentication authentication)
  {
    return toResponse(userService.findByUsername(authentication.getName()));
  }

  private MeResponse toResponse(AppUser user)
  {
    return new MeResponse(user.getUsername(), user.getRole());
  }

}
