package dk.horelican.climbing.config;

import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * A session stores who logged in and their role at that moment, not whether they are still allowed in. This filter
 * re-reads the user from the database on every request:
 * - deactivated or unknown: the session is deleted and the request continues as anonymous (401 for the API, redirect
 *   to /login for pages), so a deactivated user (FR-3, lost phone) loses access at their next request;
 * - otherwise the role for THIS request is replaced by the current role from the database, so a role change takes
 *   effect at the next request. The context saved in the session is never modified.
 * Not a @Component on purpose: Spring Boot would also register it as a plain servlet filter outside security.
 */
class CurrentUserFilter extends OncePerRequestFilter
{

  private final UserService userService;

  CurrentUserFilter(UserService userService)
  {
    this.userService = userService;
  }

  @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain filterChain) throws ServletException, IOException
  {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken))
    {
      Optional<Role> currentRole = userService.findActiveRole(authentication.getName());
      if (currentRole.isEmpty())
      {
        HttpSession session = request.getSession(false);
        if (session != null)
        {
          session.invalidate();
        }
        SecurityContextHolder.clearContext();
      }
      else
      {
        SecurityContextHolder.setContext(withRole(authentication, currentRole.get()));
      }
    }
    filterChain.doFilter(request, response);
  }

  // A new context object, so the one loaded from the session stays untouched.
  private static SecurityContext withRole(Authentication authentication, Role role)
  {
    UsernamePasswordAuthenticationToken current = UsernamePasswordAuthenticationToken.authenticated(
        authentication.getPrincipal(), null, List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
    current.setDetails(authentication.getDetails());
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(current);
    return context;
  }

}
