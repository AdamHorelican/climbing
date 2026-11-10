package dk.horelican.climbing.controller;

import dk.horelican.climbing.dto.CreateUserRequest;
import dk.horelican.climbing.dto.SetPasswordRequest;
import dk.horelican.climbing.dto.UserResponse;
import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.service.CreateResult;
import dk.horelican.climbing.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Admin only: the ADMIN role is enforced in SecurityConfig before any of these methods (or validation) runs. */
@RestController @RequestMapping("/api/v1/users") public class UserController
{

  private final UserService userService;

  public UserController(UserService userService)
  {
    this.userService = userService;
  }

  @GetMapping public List<UserResponse> findAll()
  {
    return userService.findAll().stream().map(this::toResponse).toList();
  }

  @GetMapping("/{id}") public UserResponse findById(@PathVariable Long id)
  {
    return toResponse(userService.findById(id));
  }

  // A missing or malformed Idempotency-Key is rejected with 400 by Spring MVC before this method runs.
  @PostMapping public ResponseEntity<UserResponse> create(@RequestHeader("Idempotency-Key") UUID idempotencyKey,
      @Valid @RequestBody CreateUserRequest request, Authentication authentication)
  {
    CreateResult<AppUser> result = userService.createMember(authentication.getName(), idempotencyKey,
        request.username(), request.password());
    AppUser user = result.resource();
    return ResponseEntity.status(result.status())
        .location(URI.create("/api/v1/users/" + user.getId()))
        .body(toResponse(user));
  }

  @PostMapping("/{id}/deactivate") public ResponseEntity<Void> deactivate(@PathVariable Long id,
      Authentication authentication)
  {
    userService.deactivate(authentication.getName(), id);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/{id}/password") public ResponseEntity<Void> setPassword(@PathVariable Long id,
      @Valid @RequestBody SetPasswordRequest request)
  {
    userService.setPassword(id, request.password());
    return ResponseEntity.noContent().build();
  }

  private UserResponse toResponse(AppUser user)
  {
    return new UserResponse(user.getId(), user.getUsername(), user.getRole(), user.isActive(), user.getCreatedAt());
  }

}
