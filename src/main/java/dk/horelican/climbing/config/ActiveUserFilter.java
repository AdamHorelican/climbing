package dk.horelican.climbing.config;

import dk.horelican.climbing.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * A session stores who logged in, not whether they are still allowed in. This filter re-checks the database on every
 * request, so a deactivated user (FR-3, lost phone) loses access at their next request: the session is deleted and
 * the request continues as anonymous (401 for the API, redirect to /login for pages).
 * Not a @Component on purpose: Spring Boot would also register it as a plain servlet filter outside security.
 */
class ActiveUserFilter extends OncePerRequestFilter
{

  private final UserService userService;

  ActiveUserFilter(UserService userService)
  {
    this.userService = userService;
  }

  @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain filterChain) throws ServletException, IOException
  {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)
        && !userService.isActive(authentication.getName()))
    {
      HttpSession session = request.getSession(false);
      if (session != null)
      {
        session.invalidate();
      }
      SecurityContextHolder.clearContext();
    }
    filterChain.doFilter(request, response);
  }

}
