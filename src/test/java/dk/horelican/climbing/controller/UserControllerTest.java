package dk.horelican.climbing.controller;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Admin user management. Requests act as real database users (loaded through the UserDetailsService), because
 * CurrentUserFilter checks every request against the database. Every user created here starts with a per-test
 * prefix and is deleted afterwards (their idempotency keys go with them through ON DELETE CASCADE).
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc class UserControllerTest
{

  private static final String MEMBER_PASSWORD = "member-password";
  private static final String NO_PERMISSION = "You do not have permission for this action.";

  @Autowired MockMvc mockMvc;
  @Autowired AppUserRepository appUserRepository;
  @Autowired UserDetailsService userDetailsService;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired JdbcTemplate jdbcTemplate;

  private String prefix;
  private AppUser member;

  @BeforeEach void createMember()
  {
    prefix = "t" + HexFormat.of().toHexDigits(ThreadLocalRandom.current().nextInt()) + "-";
    member = appUserRepository.save(new AppUser(prefix + "member", passwordEncoder.encode(MEMBER_PASSWORD),
        Role.MEMBER));
  }

  @AfterEach void deleteTestUsers()
  {
    jdbcTemplate.update("DELETE FROM spring_session WHERE principal_name LIKE ?", prefix + "%");
    jdbcTemplate.update("DELETE FROM app_user WHERE username LIKE ?", prefix + "%");
  }

  // ---------- admin: list, get, create ----------

  @Test void adminListsUsersWithoutPasswordHashes() throws Exception
  {
    MvcResult result = mockMvc.perform(get("/api/v1/users").with(admin()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].username", hasItem(member.getUsername())))
        .andExpect(jsonPath("$[*].username", hasItem("test-admin")))
        .andExpect(jsonPath("$[0].id").isNumber())
        .andExpect(jsonPath("$[0].role").isString())
        .andExpect(jsonPath("$[0].active").isBoolean())
        .andExpect(jsonPath("$[0].createdAt").isString())
        .andExpect(jsonPath("$[*].passwordHash").isEmpty())
        .andExpect(jsonPath("$[*].password").isEmpty())
        .andReturn();
    assertThat(result.getResponse().getContentAsString()).doesNotContain("$2a$", "$2b$", "$2y$");
  }

  @Test void adminGetsOneUserById() throws Exception
  {
    mockMvc.perform(get("/api/v1/users/" + member.getId()).with(admin()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value(member.getUsername()))
        .andExpect(jsonPath("$.role").value("MEMBER"))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.passwordHash").doesNotExist());
  }

  @Test void unknownUserIdReturns404() throws Exception
  {
    mockMvc.perform(get("/api/v1/users/999999999").with(admin())).andExpect(problem(404));
  }

  @Test void adminCreatesMember() throws Exception
  {
    String username = prefix + "new";

    MvcResult result = createUser(UUID.randomUUID(), body(username, "secret"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.username").value(username))
        .andExpect(jsonPath("$.role").value("MEMBER"))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.passwordHash").doesNotExist())
        .andReturn();

    AppUser created = appUserRepository.findByUsername(username).orElseThrow();
    assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/v1/users/" + created.getId());
    assertThat(created.getRole()).isEqualTo(Role.MEMBER);
    assertThat(created.getPasswordHash()).matches("^\\$2[aby]\\$10\\$.{53}$");
    assertThat(passwordEncoder.matches("secret", created.getPasswordHash())).isTrue();
    // The Location is a real URL.
    mockMvc.perform(get(result.getResponse().getHeader("Location")).with(admin())).andExpect(status().isOk());
  }

  @Test void roleInCreateBodyIsIgnored() throws Exception
  {
    String username = prefix + "sneaky";

    createUser(UUID.randomUUID(),
        "{\"username\":\"" + username + "\",\"password\":\"secret\",\"role\":\"ADMIN\",\"active\":false}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.role").value("MEMBER"));

    AppUser created = appUserRepository.findByUsername(username).orElseThrow();
    assertThat(created.getRole()).isEqualTo(Role.MEMBER);
    assertThat(created.isActive()).isTrue();
  }

  @Test void duplicateUsernameReturns409() throws Exception
  {
    createUser(UUID.randomUUID(), body(member.getUsername(), "secret"))
        .andExpect(problem(409))
        .andExpect(jsonPath("$.detail").value("This username is already taken."));
  }

  @Test void invalidUsernameOrPasswordReturns400() throws Exception
  {
    for (String badUsername : List.of("ab", "Upper" + prefix, prefix + "has space", "x".repeat(31), ""))
    {
      createUser(UUID.randomUUID(), body(badUsername, "secret"))
          .andExpect(problem(400))
          .andExpect(jsonPath("$.detail", containsString("username")));
    }
    createUser(UUID.randomUUID(), body(prefix + "shortpw", "ab"))
        .andExpect(problem(400))
        .andExpect(jsonPath("$.detail", containsString("password")));
    createUser(UUID.randomUUID(), "{\"password\":\"secret\"}").andExpect(problem(400));
    createUser(UUID.randomUUID(), "{not json").andExpect(problem(400));
    assertThat(countUsersStartingWith(prefix)).isEqualTo(1); // only the @BeforeEach member
  }

  // ---------- idempotency ----------

  @Test void sameIdempotencyKeyTwiceReturnsTheOriginalResponseAndCreatesOneUser() throws Exception
  {
    UUID key = UUID.randomUUID();
    String username = prefix + "retry";

    MvcResult first = createUser(key, body(username, "secret")).andExpect(status().isCreated()).andReturn();
    MvcResult second = createUser(key, body(username, "secret")).andExpect(status().isCreated()).andReturn();

    String location = first.getResponse().getHeader("Location");
    assertThat(location).isNotNull();
    assertThat(second.getResponse().getHeader("Location")).isEqualTo(location);
    assertThat(id(second)).isEqualTo(id(first));
    Integer users = jdbcTemplate.queryForObject("SELECT count(*) FROM app_user WHERE username = ?", Integer.class,
        username);
    assertThat(users).isEqualTo(1);
  }

  @Test void doubleTapWithSameKeyInParallelCreatesOneUser() throws Exception
  {
    UUID key = UUID.randomUUID();
    String username = prefix + "doubletap";
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try
    {
      Callable<MvcResult> request = () -> {
        start.await();
        return createUser(key, body(username, "secret")).andReturn();
      };
      Future<MvcResult> first = pool.submit(request);
      Future<MvcResult> second = pool.submit(request);
      start.countDown();

      // The admin row lock makes the second request wait for the first one's commit and then replay it,
      // instead of failing with 409 on the unique username.
      assertThat(first.get().getResponse().getStatus()).isEqualTo(201);
      assertThat(second.get().getResponse().getStatus()).isEqualTo(201);
      assertThat(second.get().getResponse().getHeader("Location"))
          .isEqualTo(first.get().getResponse().getHeader("Location"));
    }
    finally
    {
      pool.shutdownNow();
    }
    Integer users = jdbcTemplate.queryForObject("SELECT count(*) FROM app_user WHERE username = ?", Integer.class,
        username);
    assertThat(users).isEqualTo(1);
  }

  @Test void sameIdempotencyKeyWithOtherUsernameReturns422() throws Exception
  {
    UUID key = UUID.randomUUID();
    createUser(key, body(prefix + "first", "secret")).andExpect(status().isCreated());

    createUser(key, body(prefix + "second", "secret")).andExpect(problem(422));

    assertThat(appUserRepository.findByUsername(prefix + "second")).isEmpty();
  }

  @Test void missingOrMalformedIdempotencyKeyReturns400() throws Exception
  {
    mockMvc.perform(post("/api/v1/users").with(admin()).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body(prefix + "nokey", "secret")))
        .andExpect(problem(400));
    mockMvc.perform(post("/api/v1/users").with(admin()).with(csrf()).header("Idempotency-Key", "not-a-uuid")
            .contentType(MediaType.APPLICATION_JSON).content(body(prefix + "badkey", "secret")))
        .andExpect(problem(400));
    assertThat(countUsersStartingWith(prefix)).isEqualTo(1);
  }

  // ---------- deactivate and password ----------

  @Test void deactivatingTwiceReturns204BothTimes() throws Exception
  {
    deactivate(member.getId()).andExpect(status().isNoContent());
    deactivate(member.getId()).andExpect(status().isNoContent());

    assertThat(appUserRepository.findById(member.getId()).orElseThrow().isActive()).isFalse();
  }

  @Test void adminCannotDeactivateThemselves() throws Exception
  {
    Long adminId = appUserRepository.findByUsername("test-admin").orElseThrow().getId();

    deactivate(adminId).andExpect(problem(409));

    assertThat(appUserRepository.findById(adminId).orElseThrow().isActive()).isTrue();
  }

  @Test void deactivateOrSetPasswordOfUnknownUserReturns404() throws Exception
  {
    deactivate(999999999L).andExpect(problem(404));
    setPassword(999999999L, "{\"password\":\"new-secret\"}").andExpect(problem(404));
  }

  @Test void adminSetsNewPassword() throws Exception
  {
    setPassword(member.getId(), "{\"password\":\"new-secret\"}").andExpect(status().isNoContent());

    login(member.getUsername(), "new-secret").andExpect(redirectedUrl("/")).andExpect(authenticated());
    login(member.getUsername(), MEMBER_PASSWORD).andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
    String hash = appUserRepository.findById(member.getId()).orElseThrow().getPasswordHash();
    assertThat(hash).matches("^\\$2[aby]\\$10\\$.{53}$");
  }

  @Test void tooShortNewPasswordReturns400() throws Exception
  {
    setPassword(member.getId(), "{\"password\":\"ab\"}").andExpect(problem(400));
  }

  // ---------- permission before validation ----------

  @Test void memberGets403OnEveryUserEndpointWhateverTheBody() throws Exception
  {
    for (MockHttpServletRequestBuilder request : userEndpoints())
    {
      mockMvc.perform(request.with(as(member.getUsername())).with(csrf()))
          .andExpect(problem(403))
          .andExpect(jsonPath("$.detail").value(NO_PERMISSION));
    }
    assertThat(appUserRepository.findByUsername("test-admin").orElseThrow().isActive()).isTrue();
  }

  @Test void memberSendingTakenUsernameGets403Not409() throws Exception
  {
    mockMvc.perform(post("/api/v1/users").with(as(member.getUsername())).with(csrf())
            .header("Idempotency-Key", UUID.randomUUID().toString())
            .contentType(MediaType.APPLICATION_JSON).content(body("test-admin", "secret")))
        .andExpect(problem(403));
  }

  @Test void anonymousGets401OnEveryUserEndpoint() throws Exception
  {
    for (MockHttpServletRequestBuilder request : userEndpoints())
    {
      mockMvc.perform(request.with(csrf()))
          .andExpect(problem(401))
          .andExpect(jsonPath("$.detail").value("Login required."));
    }
  }

  @Test void adminPageIsForAdminsOnly() throws Exception
  {
    mockMvc.perform(get("/admin").with(admin())).andExpect(status().isOk()).andExpect(forwardedUrl("/admin.html"));
    mockMvc.perform(get("/admin").with(as(member.getUsername()))).andExpect(status().isForbidden());
    mockMvc.perform(get("/admin.html").with(as(member.getUsername()))).andExpect(status().isForbidden());
    mockMvc.perform(get("/admin")).andExpect(status().isFound()).andExpect(header().string("Location", "/login"));
  }

  @Test void postWithoutCsrfTokenGetsItsOwn403Message() throws Exception
  {
    mockMvc.perform(post("/api/v1/users/" + member.getId() + "/deactivate").with(admin()))
        .andExpect(problem(403))
        .andExpect(jsonPath("$.detail").value("Missing or invalid CSRF token"));
    assertThat(appUserRepository.findById(member.getId()).orElseThrow().isActive()).isTrue();
  }

  // ---------- real sessions: changes take effect at the next request ----------

  @Test void deactivatedMembersExistingSessionGets401OnNextRequest() throws Exception
  {
    Cookie session = sessionCookie(login(member.getUsername(), MEMBER_PASSWORD).andReturn());
    mockMvc.perform(get("/api/v1/me").cookie(session)).andExpect(status().isOk());

    deactivate(member.getId()).andExpect(status().isNoContent());

    mockMvc.perform(get("/api/v1/me").cookie(session)).andExpect(problem(401));
    mockMvc.perform(get("/").cookie(session)).andExpect(header().string("Location", "/login"));
  }

  @Test void roleChangedInDatabaseTakesEffectOnNextRequest() throws Exception
  {
    Cookie session = sessionCookie(login(member.getUsername(), MEMBER_PASSWORD).andReturn());
    mockMvc.perform(get("/api/v1/users").cookie(session)).andExpect(status().isForbidden());

    jdbcTemplate.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", member.getId());
    mockMvc.perform(get("/api/v1/users").cookie(session)).andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/me").cookie(session)).andExpect(jsonPath("$.role").value("ADMIN"));

    jdbcTemplate.update("UPDATE app_user SET role = 'MEMBER' WHERE id = ?", member.getId());
    mockMvc.perform(get("/api/v1/users").cookie(session)).andExpect(status().isForbidden());
  }

  // ---------- helpers ----------

  // Fresh builders every time (they are mutable). Bodies are deliberately taken, invalid or missing: a MEMBER must
  // get 403 and an anonymous user 401 before any of that is looked at.
  private List<MockHttpServletRequestBuilder> userEndpoints()
  {
    String id = String.valueOf(member.getId());
    return List.of(
        get("/api/v1/users"),
        get("/api/v1/users/" + id),
        post("/api/v1/users").header("Idempotency-Key", UUID.randomUUID().toString())
            .contentType(MediaType.APPLICATION_JSON).content(body("test-admin", "secret")),
        post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content("{broken"),
        post("/api/v1/users/" + id + "/deactivate"),
        post("/api/v1/users/" + id + "/password").contentType(MediaType.APPLICATION_JSON).content("{}"));
  }

  private RequestPostProcessor admin()
  {
    return as("test-admin");
  }

  private RequestPostProcessor as(String username)
  {
    return user(userDetailsService.loadUserByUsername(username));
  }

  private ResultActions createUser(UUID key, String json) throws Exception
  {
    return mockMvc.perform(post("/api/v1/users").with(admin()).with(csrf())
        .header("Idempotency-Key", key.toString())
        .contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions deactivate(Long id) throws Exception
  {
    return mockMvc.perform(post("/api/v1/users/" + id + "/deactivate").with(admin()).with(csrf()));
  }

  private ResultActions setPassword(Long id, String json) throws Exception
  {
    return mockMvc.perform(post("/api/v1/users/" + id + "/password").with(admin()).with(csrf())
        .contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions login(String username, String password) throws Exception
  {
    return mockMvc.perform(post("/login").param("username", username).param("password", password).with(csrf()));
  }

  private int countUsersStartingWith(String usernamePrefix)
  {
    return jdbcTemplate.queryForObject("SELECT count(*) FROM app_user WHERE username LIKE ?", Integer.class,
        usernamePrefix + "%");
  }

  private static String body(String username, String password)
  {
    return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
  }

  private static long id(MvcResult result) throws Exception
  {
    return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
  }

  /** RFC 9457 body with the given status, a human-readable detail and no stack trace. */
  private static ResultMatcher problem(int status)
  {
    List<ResultMatcher> matchers = List.of(
        status().is(status),
        content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON),
        jsonPath("$.status").value(status),
        jsonPath("$.detail").isString(),
        jsonPath("$.trace").doesNotExist(),
        content().string(not(containsString("Exception"))));
    return result -> {
      for (ResultMatcher matcher : matchers)
      {
        matcher.match(result);
      }
    };
  }

  private static Cookie sessionCookie(MvcResult result)
  {
    String header = result.getResponse().getHeaders("Set-Cookie").stream()
        .filter(value -> value.startsWith("SESSION="))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No SESSION cookie in response"));
    return new Cookie("SESSION", header.substring("SESSION=".length(), header.indexOf(';')));
  }

}
