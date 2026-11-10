package dk.horelican.climbing.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 401 and 403 are decided by Spring Security filters, before any controller, so Spring MVC's Problem Details
 * support never sees them. These handlers write the same RFC 9457 shape for the API. The bodies are fixed strings
 * (never user input), so they are written directly instead of going through Jackson.
 */
final class ProblemDetailsSecurityHandlers
{

  static final String LOGIN_REQUIRED = "Login required.";
  static final String NO_PERMISSION = "You do not have permission for this action.";
  // Different text on purpose, so the frontend can tell an expired/missing token from a permission problem.
  static final String INVALID_CSRF = "Missing or invalid CSRF token";

  private ProblemDetailsSecurityHandlers()
  {
  }

  static AuthenticationEntryPoint unauthorizedEntryPoint()
  {
    return (request, response, exception) -> write(response, 401, "Unauthorized", LOGIN_REQUIRED);
  }

  /** Problem Details for API requests; pages keep Spring's default 403 error page. */
  static AccessDeniedHandler accessDeniedHandler(RequestMatcher apiRequests)
  {
    AccessDeniedHandler pages = new AccessDeniedHandlerImpl();
    return (request, response, exception) -> {
      if (!apiRequests.matches(request))
      {
        pages.handle(request, response, exception);
        return;
      }
      write(response, 403, "Forbidden", exception instanceof CsrfException ? INVALID_CSRF : NO_PERMISSION);
    };
  }

  private static void write(HttpServletResponse response, int status, String title, String detail) throws IOException
  {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + title + "\",\"status\":" + status
        + ",\"detail\":\"" + detail + "\"}");
  }

}
