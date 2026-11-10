package dk.horelican.climbing.controller;

import com.jayway.jsonpath.JsonPath;
import dk.horelican.climbing.TestcontainersConfiguration;
import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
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

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Attempts API. Two members (A and B) and the routes are created per test and removed afterwards. Not @Transactional:
 * idempotency and the per-user lock need real commits. Requests act as real database users.
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc class AttemptControllerTest
{

  private static final String CLEAN_LEAD =
      "{\"leadOutcome\":\"CLEAN\",\"breaks\":0,\"limiter\":\"STRENGTH\",\"feltDifficulty\":\"EASY\",\"note\":\"smooth\"}";
  private static final String FINISHED_BOULDER = "{\"boulderFinished\":true,\"tries\":3,\"feltDifficulty\":\"MODERATE\"}";

  @Autowired MockMvc mockMvc;
  @Autowired AppUserRepository appUserRepository;
  @Autowired UserDetailsService userDetailsService;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired JdbcTemplate jdbcTemplate;

  private String prefix;
  private AppUser anna;
  private AppUser bob;
  private long lead6a;
  private long lead6b;
  private long boulderGreen;
  private long leadRoute;
  private long boulderRoute;
  private final List<Long> routeIds = new ArrayList<>();

  @BeforeEach void setUp()
  {
    prefix = "t" + HexFormat.of().toHexDigits(ThreadLocalRandom.current().nextInt()) + "-";
    anna = appUserRepository.save(new AppUser(prefix + "anna", passwordEncoder.encode("pw"), Role.MEMBER));
    bob = appUserRepository.save(new AppUser(prefix + "bob", passwordEncoder.encode("pw"), Role.MEMBER));
    lead6a = gradeId("LEAD", "6a");
    lead6b = gradeId("LEAD", "6b");
    boulderGreen = gradeId("BOULDER", "green");
    leadRoute = insertRoute("LEAD", "MINT", lead6a);
    boulderRoute = insertRoute("BOULDER", "MINT", boulderGreen);
  }

  @AfterEach void tearDown()
  {
    for (Long routeId : routeIds)
    {
      jdbcTemplate.update("DELETE FROM attempt WHERE route_id = ?", routeId);
      jdbcTemplate.update("DELETE FROM route WHERE id = ?", routeId);
    }
    // Their idempotency keys go with them (ON DELETE CASCADE).
    jdbcTemplate.update("DELETE FROM app_user WHERE username LIKE ?", prefix + "%");
  }

  // ---------- log, edit, delete ----------

  @Test void memberLogsLeadAttempt() throws Exception
  {
    MvcResult result = log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.routeId").value(leadRoute))
        .andExpect(jsonPath("$.discipline").value("LEAD"))
        .andExpect(jsonPath("$.grade.id").value(lead6a))
        .andExpect(jsonPath("$.grade.label").value("6a"))
        .andExpect(jsonPath("$.grade.rank").value(160))
        .andExpect(jsonPath("$.attemptedAt").isString())
        .andExpect(jsonPath("$.leadOutcome").value("CLEAN"))
        .andExpect(jsonPath("$.breaks").value(0))
        .andExpect(jsonPath("$.limiter").value("STRENGTH"))
        .andExpect(jsonPath("$.feltDifficulty").value("EASY"))
        .andExpect(jsonPath("$.note").value("smooth"))
        .andExpect(jsonPath("$.boulderFinished").isEmpty())
        .andExpect(jsonPath("$.tries").isEmpty())
        .andReturn();

    long id = id(result);
    assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/v1/attempts/" + id);
    mockMvc.perform(get("/api/v1/attempts/" + id).with(as(anna))).andExpect(status().isOk());
  }

  @Test void memberLogsBoulderAttempt() throws Exception
  {
    log(anna, boulderRoute, UUID.randomUUID(), FINISHED_BOULDER)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.discipline").value("BOULDER"))
        .andExpect(jsonPath("$.grade.label").value("green"))
        .andExpect(jsonPath("$.boulderFinished").value(true))
        .andExpect(jsonPath("$.tries").value(3))
        .andExpect(jsonPath("$.feltDifficulty").value("MODERATE"))
        .andExpect(jsonPath("$.leadOutcome").isEmpty())
        .andExpect(jsonPath("$.limiter").isEmpty());
  }

  @Test void memberEditsTheAnswers() throws Exception
  {
    long id = id(log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());

    edit(anna, id, "{\"leadOutcome\":\"TOPPED_WITH_BREAKS\",\"breaks\":2,\"limiter\":\"TECHNIQUE\","
        + "\"feltDifficulty\":\"MAX_EFFORT\",\"note\":\"pumped\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.leadOutcome").value("TOPPED_WITH_BREAKS"))
        .andExpect(jsonPath("$.breaks").value(2));

    mockMvc.perform(get("/api/v1/attempts/" + id).with(as(anna)))
        .andExpect(jsonPath("$.limiter").value("TECHNIQUE"))
        .andExpect(jsonPath("$.feltDifficulty").value("MAX_EFFORT"))
        .andExpect(jsonPath("$.note").value("pumped"))
        .andExpect(jsonPath("$.grade.label").value("6a"));
  }

  @Test void memberDeletesAnAttempt() throws Exception
  {
    long id = id(log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());

    mockMvc.perform(delete("/api/v1/attempts/" + id).with(as(anna)).with(csrf())).andExpect(status().isNoContent());

    mockMvc.perform(get("/api/v1/attempts/" + id).with(as(anna))).andExpect(problem(404));
    assertThat(historyIds(anna, leadRoute)).isEmpty();
  }

  // ---------- answers must fit the discipline ----------

  @Test void leadFieldsOnBoulderRouteAndBoulderFieldsOnLeadRouteReturn400() throws Exception
  {
    log(anna, boulderRoute, UUID.randomUUID(), CLEAN_LEAD)
        .andExpect(problem(400)).andExpect(jsonPath("$.detail", containsString("boulder")));
    log(anna, leadRoute, UUID.randomUUID(), FINISHED_BOULDER)
        .andExpect(problem(400)).andExpect(jsonPath("$.detail", containsString("lead")));
    // Mixing in a single field of the other discipline is rejected too.
    log(anna, boulderRoute, UUID.randomUUID(),
        "{\"boulderFinished\":true,\"limiter\":\"STRENGTH\",\"feltDifficulty\":\"EASY\"}").andExpect(problem(400));
    log(anna, leadRoute, UUID.randomUUID(),
        "{\"leadOutcome\":\"CLEAN\",\"breaks\":0,\"tries\":2,\"feltDifficulty\":\"EASY\"}").andExpect(problem(400));
    assertThat(attemptCount()).isZero();
  }

  @Test void missingRequiredAnswersReturn400() throws Exception
  {
    log(anna, leadRoute, UUID.randomUUID(), "{\"breaks\":0,\"feltDifficulty\":\"EASY\"}").andExpect(problem(400));
    log(anna, leadRoute, UUID.randomUUID(), "{\"leadOutcome\":\"NOT_TOPPED\",\"feltDifficulty\":\"EASY\"}")
        .andExpect(problem(400));
    log(anna, boulderRoute, UUID.randomUUID(), "{\"tries\":2,\"feltDifficulty\":\"EASY\"}").andExpect(problem(400));
    log(anna, boulderRoute, UUID.randomUUID(), "{\"boulderFinished\":true}")
        .andExpect(problem(400)).andExpect(jsonPath("$.detail", containsString("feltDifficulty")));
    assertThat(attemptCount()).isZero();
  }

  @Test void breaksMustMatchTheOutcome() throws Exception
  {
    log(anna, leadRoute, UUID.randomUUID(), "{\"leadOutcome\":\"CLEAN\",\"breaks\":1,\"feltDifficulty\":\"EASY\"}")
        .andExpect(problem(400)).andExpect(jsonPath("$.detail", containsString("clean")));
    log(anna, leadRoute, UUID.randomUUID(),
        "{\"leadOutcome\":\"TOPPED_WITH_BREAKS\",\"breaks\":0,\"feltDifficulty\":\"EASY\"}").andExpect(problem(400));
    log(anna, leadRoute, UUID.randomUUID(),
        "{\"leadOutcome\":\"NOT_TOPPED\",\"breaks\":-1,\"feltDifficulty\":\"EASY\"}").andExpect(problem(400));
    assertThat(attemptCount()).isZero();
  }

  @Test void noteLimitAndOptionalFields() throws Exception
  {
    log(anna, leadRoute, UUID.randomUUID(), "{\"leadOutcome\":\"NOT_TOPPED\",\"breaks\":0,\"feltDifficulty\":\"EASY\","
        + "\"note\":\"" + "x".repeat(501) + "\"}").andExpect(problem(400));
    // Limiter (lead), tries (boulder) and note are optional.
    log(anna, leadRoute, UUID.randomUUID(), "{\"leadOutcome\":\"NOT_TOPPED\",\"breaks\":3,\"feltDifficulty\":\"EASY\"}")
        .andExpect(status().isCreated()).andExpect(jsonPath("$.limiter").isEmpty());
    log(anna, boulderRoute, UUID.randomUUID(), "{\"boulderFinished\":false,\"feltDifficulty\":\"MAX_EFFORT\"}")
        .andExpect(status().isCreated()).andExpect(jsonPath("$.tries").isEmpty());
    log(anna, leadRoute, UUID.randomUUID(), "{\"leadOutcome\":\"NOT_TOPPED\",\"breaks\":1,\"feltDifficulty\":\"EASY\","
        + "\"note\":\"" + "x".repeat(500) + "\"}").andExpect(status().isCreated());
  }

  // ---------- grade snapshot ----------

  @Test void attemptKeepsItsGradeAfterTheAdminChangesTheRoutesGrade() throws Exception
  {
    long id = id(log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());

    mockMvc.perform(put("/api/v1/routes/" + leadRoute).with(admin()).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(routeBody("LEAD", "MINT", lead6b)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.grade.label").value("6b"));

    mockMvc.perform(get("/api/v1/attempts/" + id).with(as(anna))).andExpect(jsonPath("$.grade.label").value("6a"));
    mockMvc.perform(get("/api/v1/routes/" + leadRoute + "/attempts").with(as(anna)))
        .andExpect(jsonPath("$[0].grade.id").value(lead6a));
    // A new attempt takes the route's new grade.
    log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andExpect(jsonPath("$.grade.label").value("6b"));
  }

  // ---------- archived routes ----------

  @Test void archivedRouteRejectsNewAttemptsButKeepsHistoryEditable() throws Exception
  {
    long id = id(log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());
    mockMvc.perform(post("/api/v1/routes/" + leadRoute + "/archive").with(admin()).with(csrf()))
        .andExpect(status().isNoContent());

    log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andExpect(problem(409));

    assertThat(historyIds(anna, leadRoute)).containsExactly(id);
    edit(anna, id, "{\"leadOutcome\":\"CLEAN\",\"breaks\":0,\"feltDifficulty\":\"MODERATE\"}")
        .andExpect(status().isOk());
    mockMvc.perform(delete("/api/v1/attempts/" + id).with(as(anna)).with(csrf())).andExpect(status().isNoContent());
  }

  // ---------- privacy ----------

  @Test void otherUsersAndTheAdminGet404OnSomeoneElsesAttempt() throws Exception
  {
    long id = id(log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());

    for (RequestPostProcessor stranger : List.of(as(bob), admin()))
    {
      mockMvc.perform(get("/api/v1/attempts/" + id).with(stranger)).andExpect(problem(404));
      edit(stranger, id, "{\"leadOutcome\":\"NOT_TOPPED\",\"breaks\":9,\"feltDifficulty\":\"MAX_EFFORT\"}")
          .andExpect(problem(404));
      mockMvc.perform(delete("/api/v1/attempts/" + id).with(stranger).with(csrf())).andExpect(problem(404));
    }

    // Unchanged and still there for its owner.
    mockMvc.perform(get("/api/v1/attempts/" + id).with(as(anna)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.leadOutcome").value("CLEAN"))
        .andExpect(jsonPath("$.note").value("smooth"));
  }

  @Test void someoneElsesAttemptGetsTheSame404AsAMissingOne() throws Exception
  {
    long id = id(log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());

    String foreign = mockMvc.perform(get("/api/v1/attempts/" + id).with(as(bob))).andReturn()
        .getResponse().getContentAsString();
    String missing = mockMvc.perform(get("/api/v1/attempts/999999999").with(as(bob))).andReturn()
        .getResponse().getContentAsString();

    assertThat(foreign.replace(String.valueOf(id), "ID")).isEqualTo(missing.replace("999999999", "ID"));
  }

  @Test void historyOnARouteOnlyContainsMyOwnAttempts() throws Exception
  {
    long annas = id(log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());
    long bobs = id(log(bob, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());

    assertThat(historyIds(anna, leadRoute)).containsExactly(annas);
    assertThat(historyIds(bob, leadRoute)).containsExactly(bobs);
    mockMvc.perform(get("/api/v1/routes/" + leadRoute + "/attempts").with(admin()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isEmpty());
  }

  // ---------- idempotency ----------

  @Test void sameIdempotencyKeyTwiceCreatesExactlyOneAttempt() throws Exception
  {
    UUID key = UUID.randomUUID();

    MvcResult first = log(anna, leadRoute, key, CLEAN_LEAD).andExpect(status().isCreated()).andReturn();
    log(anna, leadRoute, key, CLEAN_LEAD)
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", first.getResponse().getHeader("Location")));

    assertThat(attemptCount()).isEqualTo(1);
  }

  @Test void sameIdempotencyKeyWithOtherAnswersReturns422() throws Exception
  {
    UUID key = UUID.randomUUID();
    log(anna, leadRoute, key, CLEAN_LEAD).andExpect(status().isCreated());

    log(anna, leadRoute, key, CLEAN_LEAD.replace("smooth", "different note")).andExpect(problem(422));

    assertThat(attemptCount()).isEqualTo(1);
  }

  @Test void keysAreScopedPerUser() throws Exception
  {
    // The same key used by two different climbers creates two attempts: keys only dedupe one user's retries.
    UUID key = UUID.randomUUID();

    log(anna, leadRoute, key, CLEAN_LEAD).andExpect(status().isCreated());
    log(bob, leadRoute, key, CLEAN_LEAD).andExpect(status().isCreated());

    assertThat(attemptCount()).isEqualTo(2);
  }

  @Test void missingIdempotencyKeyReturns400() throws Exception
  {
    mockMvc.perform(post("/api/v1/routes/" + leadRoute + "/attempts").with(as(anna)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(CLEAN_LEAD))
        .andExpect(problem(400));
    assertThat(attemptCount()).isZero();
  }

  // ---------- order ----------

  @Test void historyIsNewestFirstWithAStableOrderForEqualTimes() throws Exception
  {
    long older = insertAttempt(anna, Timestamp.from(Instant.parse("2030-01-01T09:00:00Z")));
    Timestamp sameMoment = Timestamp.from(Instant.parse("2030-01-01T10:00:00Z"));
    long tieA = insertAttempt(anna, sameMoment);
    long tieB = insertAttempt(anna, sameMoment);

    for (int i = 0; i < 5; i++)
    {
      assertThat(historyIds(anna, leadRoute)).containsExactly(tieB, tieA, older);
    }
  }

  // ---------- other errors and access ----------

  @Test void unknownRouteReturns404() throws Exception
  {
    log(anna, 999999999L, UUID.randomUUID(), CLEAN_LEAD).andExpect(problem(404));
    mockMvc.perform(get("/api/v1/routes/999999999/attempts").with(as(anna))).andExpect(problem(404));
  }

  @Test void anonymousGets401Everywhere() throws Exception
  {
    long id = id(log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andReturn());

    for (MockHttpServletRequestBuilder request : List.of(
        post("/api/v1/routes/" + leadRoute + "/attempts").header("Idempotency-Key", UUID.randomUUID().toString())
            .contentType(MediaType.APPLICATION_JSON).content(CLEAN_LEAD),
        get("/api/v1/routes/" + leadRoute + "/attempts"),
        get("/api/v1/attempts/" + id),
        put("/api/v1/attempts/" + id).contentType(MediaType.APPLICATION_JSON).content(CLEAN_LEAD),
        delete("/api/v1/attempts/" + id)))
    {
      mockMvc.perform(request.with(csrf())).andExpect(problem(401));
    }
    assertThat(attemptCount()).isEqualTo(1);
  }

  @Test void routeWithAttemptsKeepsItsDisciplineButCanChangeColourAndGrade() throws Exception
  {
    log(anna, leadRoute, UUID.randomUUID(), CLEAN_LEAD).andExpect(status().isCreated());

    mockMvc.perform(put("/api/v1/routes/" + leadRoute).with(admin()).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(routeBody("BOULDER", "MINT", boulderGreen)))
        .andExpect(problem(409))
        .andExpect(jsonPath("$.detail").value("This route already has attempts, so its discipline can't be changed."));
    mockMvc.perform(put("/api/v1/routes/" + leadRoute).with(admin()).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(routeBody("LEAD", "TEAL", lead6b)))
        .andExpect(status().isOk());
  }

  @Test void routePageIsServedToLoggedInUsersOnly() throws Exception
  {
    mockMvc.perform(get("/routes/" + leadRoute).with(as(anna)))
        .andExpect(status().isOk())
        .andExpect(forwardedUrl("/route.html"));
    mockMvc.perform(get("/routes/" + leadRoute))
        .andExpect(status().isFound())
        .andExpect(header().string("Location", "/login"));
  }

  // ---------- helpers ----------

  private ResultActions log(AppUser climber, long routeId, UUID key, String json) throws Exception
  {
    return mockMvc.perform(post("/api/v1/routes/" + routeId + "/attempts").with(as(climber)).with(csrf())
        .header("Idempotency-Key", key.toString())
        .contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions edit(AppUser climber, long attemptId, String json) throws Exception
  {
    return edit(as(climber), attemptId, json);
  }

  private ResultActions edit(RequestPostProcessor climber, long attemptId, String json) throws Exception
  {
    return mockMvc.perform(put("/api/v1/attempts/" + attemptId).with(climber).with(csrf())
        .contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private List<Long> historyIds(AppUser climber, long routeId) throws Exception
  {
    String json = mockMvc.perform(get("/api/v1/routes/" + routeId + "/attempts").with(as(climber)))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    List<Number> ids = JsonPath.read(json, "$[*].id");
    return ids.stream().map(Number::longValue).toList();
  }

  private long insertAttempt(AppUser climber, Timestamp attemptedAt)
  {
    return jdbcTemplate.queryForObject("INSERT INTO attempt (user_id, route_id, discipline, grade_id, lead_outcome,"
            + " breaks, felt_difficulty, attempted_at) VALUES (?, ?, 'LEAD', ?, 'NOT_TOPPED', 0, 'EASY', ?) RETURNING id",
        Long.class, climber.getId(), leadRoute, lead6a, attemptedAt);
  }

  private long insertRoute(String discipline, String colour, long gradeId)
  {
    long id = jdbcTemplate.queryForObject(
        "INSERT INTO route (discipline, hold_colour, grade_id) VALUES (?, ?, ?) RETURNING id", Long.class,
        discipline, colour, gradeId);
    routeIds.add(id);
    return id;
  }

  private int attemptCount()
  {
    return jdbcTemplate.queryForObject("SELECT count(*) FROM attempt WHERE route_id IN (?, ?)", Integer.class,
        leadRoute, boulderRoute);
  }

  private long gradeId(String discipline, String label)
  {
    return jdbcTemplate.queryForObject("SELECT id FROM grade WHERE discipline = ? AND label = ?", Long.class,
        discipline, label);
  }

  private RequestPostProcessor admin()
  {
    return user(userDetailsService.loadUserByUsername("test-admin"));
  }

  private RequestPostProcessor as(AppUser climber)
  {
    return user(userDetailsService.loadUserByUsername(climber.getUsername()));
  }

  private static String routeBody(String discipline, String holdColour, long gradeId)
  {
    return "{\"discipline\":\"" + discipline + "\",\"holdColour\":\"" + holdColour + "\",\"gradeId\":" + gradeId + "}";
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

}
