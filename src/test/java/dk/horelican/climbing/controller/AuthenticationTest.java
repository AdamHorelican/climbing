package dk.horelican.climbing.controller;

import dk.horelican.climbing.TestcontainersConfiguration;
import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Real logins through the security filter chain. Not @Transactional on purpose: the login must really commit its
// session to spring_session for the session tests to mean anything, so the test users are deleted in @AfterEach.
@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc class AuthenticationTest
{

  private static final String PASSWORD = "correct-password";

  @Autowired MockMvc mockMvc;
  @Autowired AppUserRepository appUserRepository;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired JdbcTemplate jdbcTemplate;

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

  @Test void healthIsPublic() throws Exception
  {
    mockMvc.perform(get("/api/v1/health")).andExpect(status().isOk());
  }

  @Test void loginPageAndCssArePublic() throws Exception
  {
    mockMvc.perform(get("/login")).andExpect(status().isOk()).andExpect(forwardedUrl("/login.html"));
    mockMvc.perform(get("/css/app.css")).andExpect(status().isOk());
  }

  @Test void pageWithoutLoginRedirectsToLoginWithRelativeUrl() throws Exception
  {
    // Exactly "/login", never "http://...": behind tailscale serve an absolute http URL would break HTTPS.
    mockMvc.perform(get("/")).andExpect(status().isFound()).andExpect(header().string("Location", "/login"));
  }

  @Test void apiWithoutLoginReturns401WithoutRedirect() throws Exception
  {
    mockMvc.perform(get("/api/v1/grades").param("discipline", "LEAD"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().doesNotExist("Location"));
  }

  @Test void correctLoginSucceeds() throws Exception
  {
    login(username, PASSWORD).andExpect(redirectedUrl("/")).andExpect(authenticated().withUsername(username));
  }

  @Test void wrongPasswordAndUnknownUsernameGetTheSameError() throws Exception
  {
    login(username, "wrong-password").andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
    login("no-such-user", PASSWORD).andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
  }

  @Test void failedLoginDoesNotCreateSession() throws Exception
  {
    Integer before = jdbcTemplate.queryForObject("SELECT count(*) FROM spring_session", Integer.class);

    login(username, "wrong-password").andExpect(redirectedUrl("/login?error"));

    Integer after = jdbcTemplate.queryForObject("SELECT count(*) FROM spring_session", Integer.class);
    assertThat(after).isEqualTo(before);
  }

  @Test void loginWithoutCsrfTokenIsRejected() throws Exception
  {
    mockMvc.perform(post("/login").param("username", username).param("password", PASSWORD))
        .andExpect(status().isForbidden());
  }

  @Test void deactivatedUserCannotLogIn() throws Exception
  {
    deactivate(username);

    login(username, PASSWORD).andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
  }

  @Test void existingSessionOfDeactivatedUserIsRejected() throws Exception
  {
    Cookie session = sessionCookie(login(username, PASSWORD).andReturn());
    mockMvc.perform(get("/api/v1/grades").param("discipline", "LEAD").cookie(session)).andExpect(status().isOk());

    deactivate(username);

    mockMvc.perform(get("/api/v1/grades").param("discipline", "LEAD").cookie(session))
        .andExpect(status().isUnauthorized());
    Integer sessions = jdbcTemplate.queryForObject("SELECT count(*) FROM spring_session WHERE principal_name = ?",
        Integer.class, username);
    assertThat(sessions).isZero();
  }

  @Test void sessionIsStoredInDatabaseWithoutPasswordHash() throws Exception
  {
    login(username, PASSWORD).andExpect(authenticated());

    List<byte[]> attributes = jdbcTemplate.queryForList(
        "SELECT a.attribute_bytes FROM spring_session_attributes a "
            + "JOIN spring_session s ON s.primary_id = a.session_primary_id WHERE s.principal_name = ?",
        byte[].class, username);
    assertThat(attributes).isNotEmpty();
    for (byte[] bytes : attributes)
    {
      assertThat(new String(bytes, StandardCharsets.ISO_8859_1)).doesNotContain("$2a$");
    }
  }

  @Test void storedPasswordIsBcryptHash()
  {
    String hash = jdbcTemplate.queryForObject("SELECT password_hash FROM app_user WHERE username = ?", String.class,
        "test-admin");

    assertThat(hash).matches("^\\$2[aby]\\$10\\$.{53}$").isNotEqualTo("test-admin-password");
    assertThat(passwordEncoder.matches("test-admin-password", hash)).isTrue();
  }

  private ResultActions login(String username, String password) throws Exception
  {
    return mockMvc.perform(post("/login").param("username", username).param("password", password).with(csrf()));
  }

  private void deactivate(String username)
  {
    jdbcTemplate.update("UPDATE app_user SET active = false WHERE username = ?", username);
  }

  // Only the cookie value is used here; its attributes are checked against the real server in RealServerTest.
  private static Cookie sessionCookie(MvcResult result)
  {
    String header = result.getResponse().getHeaders("Set-Cookie").stream()
        .filter(value -> value.startsWith("SESSION="))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No SESSION cookie in response"));
    return new Cookie("SESSION", header.substring("SESSION=".length(), header.indexOf(';')));
  }

}
