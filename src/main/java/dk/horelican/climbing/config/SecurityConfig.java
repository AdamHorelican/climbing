package dk.horelican.climbing.config;

import dk.horelican.climbing.service.UserService;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.DispatcherTypeRequestMatcher;

import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.pathPattern;

@Configuration public class SecurityConfig
{

  @Bean public PasswordEncoder passwordEncoder()
  {
    return new BCryptPasswordEncoder();
  }

  @Bean public SecurityFilterChain securityFilterChain(HttpSecurity http, UserService userService)
  {
    http
        .authorizeHttpRequests(auth -> auth
            // Spring Security also checks server-side forwards. Only /login -> /login.html must be open to anonymous
            // users. The other forward, / -> /index.html, needs no rule: "/" itself already requires login, so only
            // logged-in users ever reach it, and anyRequest().authenticated() lets them through.
            .requestMatchers(new AndRequestMatcher(new DispatcherTypeRequestMatcher(DispatcherType.FORWARD),
                pathPattern("/login.html"))).permitAll()
            // Error pages (e.g. 404 for a missing file) keep their real status instead of becoming a login redirect.
            .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
            // Checked here, before the request reaches a controller: permission always wins over validation.
            // hasRole sees the CURRENT role from the database (CurrentUserFilter), not the one saved at login.
            .requestMatchers("/api/v1/users", "/api/v1/users/**", "/admin", "/admin.html").hasRole("ADMIN")
            // Every climber logs their own attempts on a route (privacy is enforced in the attempt queries). This must
            // come before the next rules, which make every other write under /api/v1/routes ADMIN only.
            .requestMatchers("/api/v1/routes/*/attempts").authenticated()
            // Every logged-in user may read routes; any other method on routes is ADMIN only (deny by default).
            .requestMatchers(HttpMethod.GET, "/api/v1/routes", "/api/v1/routes/**").authenticated()
            .requestMatchers("/api/v1/routes", "/api/v1/routes/**").hasRole("ADMIN")
            .requestMatchers("/login", "/api/v1/health", "/css/**").permitAll()
            .anyRequest().authenticated())
        .formLogin(form -> form
            .loginPage("/login")
            .defaultSuccessUrl("/", true)
            .failureHandler(loginFailureHandler()))
        .exceptionHandling(ex -> ex
            .authenticationEntryPoint(authenticationEntryPoint())
            .accessDeniedHandler(ProblemDetailsSecurityHandlers.accessDeniedHandler(pathPattern("/api/**"))))
        // No saved requests: no session for anonymous visitors, and after login always go to the routes screen.
        .requestCache(cache -> cache.disable())
        .csrf(csrf -> csrf
            .csrfTokenRepository(csrfTokenRepository())
            .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
        .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
        .addFilterBefore(new CurrentUserFilter(userService), AuthorizationFilter.class);
    return http.build();
  }

  // One failure URL for every reason, so the page cannot reveal which usernames exist. By default the handler stores
  // the exception in a new session; we never read it, and anonymous failed logins should not create session rows.
  private AuthenticationFailureHandler loginFailureHandler()
  {
    SimpleUrlAuthenticationFailureHandler handler = new SimpleUrlAuthenticationFailureHandler("/login?error");
    handler.setAllowSessionCreation(false);
    return handler;
  }

  // API calls get a 401 Problem Details body; pages are redirected to the login page.
  private AuthenticationEntryPoint authenticationEntryPoint()
  {
    LoginUrlAuthenticationEntryPoint loginPage = new LoginUrlAuthenticationEntryPoint("/login");
    // Relative "Location: /login": behind tailscale serve the app only sees http, and an absolute URL built from
    // the request would send the browser to http://. A relative URL keeps whatever scheme the browser used.
    loginPage.setFavorRelativeUris(true);
    return DelegatingAuthenticationEntryPoint.builder()
        .addEntryPointFor(ProblemDetailsSecurityHandlers.unauthorizedEntryPoint(), pathPattern("/api/**"))
        .defaultEntryPoint(loginPage)
        .build();
  }

  // Static pages cannot have the token rendered into them, so JavaScript reads it from this cookie and sends it
  // back as the _csrf form field or the X-XSRF-TOKEN header. The plain (non-XOR) handler accepts the cookie value
  // as is; XOR masking only protects tokens written into response bodies, which never happens here.
  private CookieCsrfTokenRepository csrfTokenRepository()
  {
    CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
    repository.setCookieCustomizer(cookie -> cookie.secure(true).sameSite("Lax"));
    return repository;
  }

}
