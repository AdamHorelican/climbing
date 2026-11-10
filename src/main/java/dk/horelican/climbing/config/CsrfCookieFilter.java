package dk.horelican.climbing.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Spring Security loads the CSRF token lazily, so the XSRF-TOKEN cookie would only be written once something asks
 * for the token. Static pages never do, so this filter asks on every request.
 */
class CsrfCookieFilter extends OncePerRequestFilter
{

  @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain filterChain) throws ServletException, IOException
  {
    CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
    if (csrfToken != null)
    {
      csrfToken.getToken();
    }
    filterChain.doFilter(request, response);
  }

}
