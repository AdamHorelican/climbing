package dk.horelican.climbing.controller;

import dk.horelican.climbing.TestcontainersConfiguration;
import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs against the real embedded Tomcat instead of MockMvc, for behaviour MockMvc cannot show: Spring Boot applies
 * server.servlet.session.cookie.* only when an embedded server runs, only real Tomcat decides whether a redirect stays
 * relative, and MockMvc performs neither real forwards (/login -> /login.html) nor error dispatches (404 -> /error).
 * All of that matters in production, so it is checked here over real HTTP (the JDK client does not follow redirects).
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealServerTest
{

  private static final String PASSWORD = "correct-password";

  @LocalServerPort int port;
  @Autowired AppUserRepository appUserRepository;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired JdbcTemplate jdbcTemplate;

  private final HttpClient client = HttpClient.newHttpClient();
  private String username;

  @BeforeEach void createMember()
  {
    username = "member-" + UUID.randomUUID();
    appUserRepository.save(new AppUser(username, passwordEncoder.encode(PASSWORD), Role.MEMBER));
  }

  @AfterEach void deleteMember()
  {
    jdbcTemplate.update("DELETE FROM spring_session WHERE principal_name = ?", username);
    jdbcTemplate.update("DELETE FROM app_user WHERE username = ?", username);
  }

  @Test void redirectToLoginIsRelative() throws Exception
  {
    HttpResponse<String> response = client.send(HttpRequest.newBuilder(uri("/")).build(),
        HttpResponse.BodyHandlers.ofString());

    assertThat(response.statusCode()).isEqualTo(302);
    assertThat(response.headers().firstValue("Location")).hasValue("/login");
  }

  @Test void loginSetsSecureHttpOnlySessionCookieForThirtyDays() throws Exception
  {
    HttpResponse<String> loginPage = client.send(HttpRequest.newBuilder(uri("/login")).build(),
        HttpResponse.BodyHandlers.ofString());
    String xsrfToken = cookieValue(setCookie(loginPage, "XSRF-TOKEN"));

    String form = "username=" + encode(username) + "&password=" + encode(PASSWORD) + "&_csrf=" + encode(xsrfToken);
    HttpResponse<String> login = client.send(HttpRequest.newBuilder(uri("/login"))
        .header("Content-Type", "application/x-www-form-urlencoded")
        .header("Cookie", "XSRF-TOKEN=" + xsrfToken)
        .POST(HttpRequest.BodyPublishers.ofString(form))
        .build(), HttpResponse.BodyHandlers.ofString());

    assertThat(login.statusCode()).isEqualTo(302);
    assertThat(login.headers().firstValue("Location")).hasValue("/");
    String sessionCookie = setCookie(login, "SESSION");
    assertThat(sessionCookie).contains("HttpOnly", "Secure", "SameSite=Lax", "Max-Age=2592000");

    // The / -> /index.html forward works for a logged-in user without its own permit rule.
    HttpResponse<String> startPage = get("/", "SESSION=" + cookieValue(sessionCookie));
    assertThat(startPage.statusCode()).isEqualTo(200);
    assertThat(startPage.body()).contains("<nav>");
  }

  @Test void loginPageIsServedToAnonymousUsersOnlyThroughTheForward() throws Exception
  {
    HttpResponse<String> loginPage = get("/login", null);
    assertThat(loginPage.statusCode()).isEqualTo(200);
    assertThat(loginPage.body()).contains("id=\"login-form\"");

    // Only the forward is open; requesting the file directly is a normal protected request.
    HttpResponse<String> direct = get("/login.html", null);
    assertThat(direct.statusCode()).isEqualTo(302);
    assertThat(direct.headers().firstValue("Location")).hasValue("/login");
  }

  @Test void missingFileGivesAnonymousUserA404NotALoginRedirect() throws Exception
  {
    HttpResponse<String> response = get("/css/missing.css", null);

    assertThat(response.statusCode()).isEqualTo(404);
  }

  private HttpResponse<String> get(String path, String cookie) throws Exception
  {
    HttpRequest.Builder request = HttpRequest.newBuilder(uri(path));
    if (cookie != null)
    {
      request.header("Cookie", cookie);
    }
    return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private URI uri(String path)
  {
    return URI.create("http://localhost:" + port + path);
  }

  private static String setCookie(HttpResponse<?> response, String name)
  {
    return response.headers().allValues("Set-Cookie").stream()
        .filter(value -> value.startsWith(name + "="))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No " + name + " cookie in " + response.headers().map()));
  }

  private static String cookieValue(String setCookie)
  {
    int end = setCookie.indexOf(';');
    return setCookie.substring(setCookie.indexOf('=') + 1, end < 0 ? setCookie.length() : end);
  }

  private static String encode(String value)
  {
    return URLEncoder.encode(value, UTF_8);
  }

}
