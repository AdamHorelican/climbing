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
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Routes API. This class owns the route table: every test starts and ends with no routes, so list results can be
 * compared exactly. Requests act as real database users because CurrentUserFilter checks each request against the DB.
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc class RouteControllerTest
{

  private static final String NO_PERMISSION = "You do not have permission for this action.";

  @Autowired MockMvc mockMvc;
  @Autowired AppUserRepository appUserRepository;
  @Autowired UserDetailsService userDetailsService;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired JdbcTemplate jdbcTemplate;

  private String prefix;
  private AppUser member;
  private long lead6a;
  private long lead6b;
  private long boulderGreen;
  private long boulderBlue;

  @BeforeEach void setUp()
  {
    deleteRoutes();
    prefix = "t" + HexFormat.of().toHexDigits(ThreadLocalRandom.current().nextInt()) + "-";
    member = appUserRepository.save(new AppUser(prefix + "member", passwordEncoder.encode("pw"), Role.MEMBER));
    lead6a = gradeId("LEAD", "6a");
    lead6b = gradeId("LEAD", "6b");
    boulderGreen = gradeId("BOULDER", "green");
    boulderBlue = gradeId("BOULDER", "blue");
  }

  @AfterEach void tearDown()
  {
    deleteRoutes();
    jdbcTemplate.update("DELETE FROM app_user WHERE username LIKE ?", prefix + "%");
  }

  // ---------- admin: create, edit, archive ----------

  @Test void adminCreatesRoute() throws Exception
  {
    MvcResult result = createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.discipline").value("LEAD"))
        .andExpect(jsonPath("$.holdColour").value("RED"))
        .andExpect(jsonPath("$.grade.id").value(lead6a))
        .andExpect(jsonPath("$.grade.label").value("6a"))
        .andExpect(jsonPath("$.grade.rank").value(160))
        .andExpect(jsonPath("$.createdAt").isString())
        .andExpect(jsonPath("$.archived").value(false))
        .andReturn();

    long id = id(result);
    assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/v1/routes/" + id);
    mockMvc.perform(get("/api/v1/routes/" + id).with(admin())).andExpect(status().isOk());
  }

  @Test void adminEditsAllFieldsIncludingGrade() throws Exception
  {
    long id = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());

    mockMvc.perform(put("/api/v1/routes/" + id).with(admin()).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body("BOULDER", "TEAL", boulderGreen)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.discipline").value("BOULDER"))
        .andExpect(jsonPath("$.holdColour").value("TEAL"))
        .andExpect(jsonPath("$.grade.label").value("green"));

    mockMvc.perform(get("/api/v1/routes/" + id).with(as(member.getUsername())))
        .andExpect(jsonPath("$.discipline").value("BOULDER"))
        .andExpect(jsonPath("$.grade.id").value(boulderGreen));
  }

  @Test void archivedRouteDisappearsFromListButCanStillBeFetched() throws Exception
  {
    long kept = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());
    long archived = id(createRoute(UUID.randomUUID(), "LEAD", "BLUE", lead6b).andReturn());

    archive(archived).andExpect(status().isNoContent());

    assertThat(listIds(get("/api/v1/routes"))).containsExactly(kept);
    mockMvc.perform(get("/api/v1/routes/" + archived).with(as(member.getUsername())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.archived").value(true));
  }

  @Test void archivingTwiceReturns204BothTimes() throws Exception
  {
    long id = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());

    archive(id).andExpect(status().isNoContent());
    archive(id).andExpect(status().isNoContent());
  }

  @Test void editingArchivedRouteReturns409() throws Exception
  {
    long id = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());
    archive(id).andExpect(status().isNoContent());

    update(id, body("LEAD", "BLUE", lead6b)).andExpect(problem(409));

    mockMvc.perform(get("/api/v1/routes/" + id).with(admin())).andExpect(jsonPath("$.holdColour").value("RED"));
  }

  @Test void unknownRouteIdReturns404() throws Exception
  {
    mockMvc.perform(get("/api/v1/routes/999999999").with(admin())).andExpect(problem(404));
    update(999999999L, body("LEAD", "RED", lead6a)).andExpect(problem(404));
    archive(999999999L).andExpect(problem(404));
  }

  // ---------- no two identical active routes ----------

  private static final String DUPLICATE = "An identical active route already exists";

  @Test void creatingAnIdenticalActiveRouteReturns409() throws Exception
  {
    createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andExpect(status().isCreated());

    createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a)
        .andExpect(problem(409))
        .andExpect(jsonPath("$.detail").value(DUPLICATE));

    assertThat(routeCount()).isEqualTo(1);
    // Differing in just one field is a different route.
    createRoute(UUID.randomUUID(), "LEAD", "BLUE", lead6a).andExpect(status().isCreated());
    createRoute(UUID.randomUUID(), "LEAD", "RED", lead6b).andExpect(status().isCreated());
  }

  @Test void editingIntoAnIdenticalActiveRouteReturns409() throws Exception
  {
    createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andExpect(status().isCreated());
    long blue = id(createRoute(UUID.randomUUID(), "LEAD", "BLUE", lead6a).andReturn());

    update(blue, body("LEAD", "RED", lead6a))
        .andExpect(problem(409))
        .andExpect(jsonPath("$.detail").value(DUPLICATE));

    mockMvc.perform(get("/api/v1/routes/" + blue).with(admin())).andExpect(jsonPath("$.holdColour").value("BLUE"));
  }

  @Test void savingARouteWithoutChangesIsNotADuplicateOfItself() throws Exception
  {
    long id = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());

    update(id, body("LEAD", "RED", lead6a)).andExpect(status().isOk());
  }

  @Test void afterArchivingTheSameRouteCanBeCreatedAgain() throws Exception
  {
    long old = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());
    archive(old).andExpect(status().isNoContent());

    long renewed = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a)
        .andExpect(status().isCreated()).andReturn());

    assertThat(renewed).isNotEqualTo(old);
    assertThat(listIds(get("/api/v1/routes"))).containsExactly(renewed);
  }

  @Test void idempotencyRetryReturnsTheOriginal201NotA409() throws Exception
  {
    UUID key = UUID.randomUUID();
    MvcResult first = createRoute(key, "LEAD", "RED", lead6a).andExpect(status().isCreated()).andReturn();

    // The route now exists, but a retry of the same request is recognised by its key before the duplicate check.
    createRoute(key, "LEAD", "RED", lead6a)
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", first.getResponse().getHeader("Location")));

    assertThat(routeCount()).isEqualTo(1);
  }

  // ---------- grade must fit the discipline ----------

  @Test void leadRouteWithBoulderGradeReturns400() throws Exception
  {
    createRoute(UUID.randomUUID(), "LEAD", "RED", boulderGreen)
        .andExpect(problem(400))
        .andExpect(jsonPath("$.detail", containsString("discipline")));

    long id = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());
    update(id, body("LEAD", "RED", boulderGreen)).andExpect(problem(400));
    // Changing the discipline without a matching grade is caught too.
    update(id, body("BOULDER", "RED", lead6a)).andExpect(problem(400));
    assertThat(routeCount()).isEqualTo(1);
  }

  @Test void unknownGradeOrInvalidBodyReturns400() throws Exception
  {
    createRoute(UUID.randomUUID(), "LEAD", "RED", 999999999L).andExpect(problem(400));
    createRoute(UUID.randomUUID(), "{\"discipline\":\"LEAD\",\"holdColour\":\"CHARTREUSE\",\"gradeId\":" + lead6a + "}")
        .andExpect(problem(400));
    createRoute(UUID.randomUUID(), "{\"discipline\":\"LEAD\",\"holdColour\":\"RED\"}").andExpect(problem(400));
    assertThat(routeCount()).isZero();
  }

  // ---------- list: filters and order ----------

  @Test void filtersWorkAloneAndCombined() throws Exception
  {
    long leadRed6a = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());
    long leadBlue6b = id(createRoute(UUID.randomUUID(), "LEAD", "BLUE", lead6b).andReturn());
    long boulderRedGreen = id(createRoute(UUID.randomUUID(), "BOULDER", "RED", boulderGreen).andReturn());
    long boulderBlueGreen = id(createRoute(UUID.randomUUID(), "BOULDER", "BLUE", boulderGreen).andReturn());

    // No filter: everything, newest first.
    assertThat(listIds(get("/api/v1/routes")))
        .containsExactly(boulderBlueGreen, boulderRedGreen, leadBlue6b, leadRed6a);
    // Alone.
    assertThat(listIds(get("/api/v1/routes").param("discipline", "LEAD"))).containsExactly(leadBlue6b, leadRed6a);
    assertThat(listIds(get("/api/v1/routes").param("holdColour", "RED")))
        .containsExactly(boulderRedGreen, leadRed6a);
    assertThat(listIds(get("/api/v1/routes").param("gradeId", String.valueOf(boulderGreen))))
        .containsExactly(boulderBlueGreen, boulderRedGreen);
    // Combined.
    assertThat(listIds(get("/api/v1/routes").param("discipline", "BOULDER").param("holdColour", "RED")))
        .containsExactly(boulderRedGreen);
    assertThat(listIds(get("/api/v1/routes").param("discipline", "LEAD").param("gradeId", String.valueOf(lead6b))))
        .containsExactly(leadBlue6b);
    assertThat(listIds(get("/api/v1/routes").param("discipline", "BOULDER")
        .param("gradeId", String.valueOf(boulderGreen)).param("holdColour", "BLUE")))
        .containsExactly(boulderBlueGreen);
    // A combination with no match is an empty list, not an error.
    assertThat(listIds(get("/api/v1/routes").param("discipline", "LEAD").param("holdColour", "TEAL"))).isEmpty();
    assertThat(listIds(get("/api/v1/routes").param("gradeId", String.valueOf(boulderBlue)))).isEmpty();
  }

  @Test void invalidFiltersReturn400() throws Exception
  {
    // Grade of another discipline than the discipline filter.
    mockMvc.perform(get("/api/v1/routes").param("discipline", "LEAD").param("gradeId", String.valueOf(boulderGreen))
        .with(as(member.getUsername()))).andExpect(problem(400));
    mockMvc.perform(get("/api/v1/routes").param("gradeId", "999999999").with(as(member.getUsername())))
        .andExpect(problem(400));
    mockMvc.perform(get("/api/v1/routes").param("holdColour", "CHARTREUSE").with(as(member.getUsername())))
        .andExpect(problem(400));
    mockMvc.perform(get("/api/v1/routes").param("discipline", "SKIING").with(as(member.getUsername())))
        .andExpect(problem(400));
  }

  @Test void newestFirstAndTiesAlwaysInTheSameOrder() throws Exception
  {
    long first = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());
    long second = id(createRoute(UUID.randomUUID(), "LEAD", "BLUE", lead6a).andReturn());
    long third = id(createRoute(UUID.randomUUID(), "LEAD", "PINK", lead6a).andReturn());
    assertThat(listIds(get("/api/v1/routes"))).containsExactly(third, second, first);

    // Two routes created at exactly the same moment: the higher id comes first, every time.
    Timestamp sameMoment = Timestamp.from(Instant.parse("2030-01-01T10:00:00Z"));
    long tieA = insertRoute("BOULDER", "RED", boulderGreen, sameMoment);
    long tieB = insertRoute("BOULDER", "BLUE", boulderGreen, sameMoment);
    for (int i = 0; i < 5; i++)
    {
      assertThat(listIds(get("/api/v1/routes"))).containsExactly(tieB, tieA, third, second, first);
    }
  }

  // ---------- permissions ----------

  @Test void memberGets403OnCreateEditAndArchive() throws Exception
  {
    long id = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());

    for (MockHttpServletRequestBuilder request : writeEndpoints(id))
    {
      // With a valid CSRF token, so the 403 can only come from the role check.
      mockMvc.perform(request.with(as(member.getUsername())).with(csrf()))
          .andExpect(problem(403))
          .andExpect(jsonPath("$.detail").value(NO_PERMISSION));
    }
    assertThat(routeCount()).isEqualTo(1);
    mockMvc.perform(get("/api/v1/routes/" + id).with(admin()))
        .andExpect(jsonPath("$.holdColour").value("RED"))
        .andExpect(jsonPath("$.archived").value(false));
  }

  @Test void anonymousGets401OnCreateEditArchiveAndReading() throws Exception
  {
    long id = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());

    for (MockHttpServletRequestBuilder request : writeEndpoints(id))
    {
      mockMvc.perform(request.with(csrf())).andExpect(problem(401));
    }
    mockMvc.perform(get("/api/v1/routes")).andExpect(problem(401));
    mockMvc.perform(get("/api/v1/routes/" + id)).andExpect(problem(401));
  }

  @Test void memberCanReadTheListAndOneRoute() throws Exception
  {
    long id = id(createRoute(UUID.randomUUID(), "LEAD", "RED", lead6a).andReturn());

    mockMvc.perform(get("/api/v1/routes").with(as(member.getUsername())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(id))
        .andExpect(jsonPath("$[0].grade.label").value("6a"));
    mockMvc.perform(get("/api/v1/routes/" + id).with(as(member.getUsername()))).andExpect(status().isOk());
  }

  // ---------- idempotency (shared mechanism with members) ----------

  @Test void sameIdempotencyKeyTwiceCreatesExactlyOneRoute() throws Exception
  {
    UUID key = UUID.randomUUID();

    MvcResult first = createRoute(key, "LEAD", "RED", lead6a).andExpect(status().isCreated()).andReturn();
    MvcResult second = createRoute(key, "LEAD", "RED", lead6a).andExpect(status().isCreated()).andReturn();

    assertThat(second.getResponse().getHeader("Location")).isEqualTo(first.getResponse().getHeader("Location"));
    assertThat(routeCount()).isEqualTo(1);
  }

  @Test void retryStillReplaysAfterTheRouteWasEdited() throws Exception
  {
    UUID key = UUID.randomUUID();
    long id = id(createRoute(key, "LEAD", "RED", lead6a).andReturn());
    update(id, body("LEAD", "BLUE", lead6b)).andExpect(status().isOk());

    // A late retry of the original request is recognised by its fingerprint, not by the (changed) route.
    createRoute(key, "LEAD", "RED", lead6a)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(id));
    assertThat(routeCount()).isEqualTo(1);
  }

  @Test void sameIdempotencyKeyWithDifferentBodyReturns422() throws Exception
  {
    UUID key = UUID.randomUUID();
    createRoute(key, "LEAD", "RED", lead6a).andExpect(status().isCreated());

    createRoute(key, "LEAD", "BLUE", lead6a).andExpect(problem(422));

    assertThat(routeCount()).isEqualTo(1);
  }

  @Test void keyUsedForAMemberCannotBeReusedForARoute() throws Exception
  {
    UUID key = UUID.randomUUID();
    mockMvc.perform(post("/api/v1/users").with(admin()).with(csrf()).header("Idempotency-Key", key.toString())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"" + prefix + "new\",\"password\":\"secret\"}"))
        .andExpect(status().isCreated());

    createRoute(key, "LEAD", "RED", lead6a).andExpect(problem(422));

    assertThat(routeCount()).isZero();
  }

  @Test void missingIdempotencyKeyReturns400() throws Exception
  {
    mockMvc.perform(post("/api/v1/routes").with(admin()).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body("LEAD", "RED", lead6a)))
        .andExpect(problem(400));
    assertThat(routeCount()).isZero();
  }

  // ---------- helpers ----------

  // Fresh builders every time (they are mutable).
  private List<MockHttpServletRequestBuilder> writeEndpoints(long id)
  {
    return List.of(
        post("/api/v1/routes").header("Idempotency-Key", UUID.randomUUID().toString())
            .contentType(MediaType.APPLICATION_JSON).content(body("LEAD", "BLUE", lead6a)),
        put("/api/v1/routes/" + id).contentType(MediaType.APPLICATION_JSON).content(body("LEAD", "BLUE", lead6a)),
        post("/api/v1/routes/" + id + "/archive"));
  }

  private ResultActions createRoute(UUID key, String discipline, String holdColour, long gradeId) throws Exception
  {
    return createRoute(key, body(discipline, holdColour, gradeId));
  }

  private ResultActions createRoute(UUID key, String json) throws Exception
  {
    return mockMvc.perform(post("/api/v1/routes").with(admin()).with(csrf())
        .header("Idempotency-Key", key.toString())
        .contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions update(long id, String json) throws Exception
  {
    return mockMvc.perform(put("/api/v1/routes/" + id).with(admin()).with(csrf())
        .contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions archive(long id) throws Exception
  {
    return mockMvc.perform(post("/api/v1/routes/" + id + "/archive").with(admin()).with(csrf()));
  }

  private List<Long> listIds(MockHttpServletRequestBuilder request) throws Exception
  {
    String json = mockMvc.perform(request.with(as(member.getUsername())))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    List<Number> ids = JsonPath.read(json, "$[*].id");
    return ids.stream().map(Number::longValue).toList();
  }

  private long insertRoute(String discipline, String holdColour, long gradeId, Timestamp createdAt)
  {
    return jdbcTemplate.queryForObject(
        "INSERT INTO route (discipline, hold_colour, grade_id, created_at) VALUES (?, ?, ?, ?) RETURNING id",
        Long.class, discipline, holdColour, gradeId, createdAt);
  }

  private void deleteRoutes()
  {
    jdbcTemplate.update("DELETE FROM attempt");
    jdbcTemplate.update("DELETE FROM idempotency_key WHERE resource_type IN ('ROUTE', 'ATTEMPT')");
    jdbcTemplate.update("DELETE FROM route");
  }

  private int routeCount()
  {
    return jdbcTemplate.queryForObject("SELECT count(*) FROM route", Integer.class);
  }

  private long gradeId(String discipline, String label)
  {
    return jdbcTemplate.queryForObject("SELECT id FROM grade WHERE discipline = ? AND label = ?", Long.class,
        discipline, label);
  }

  private RequestPostProcessor admin()
  {
    return as("test-admin");
  }

  private RequestPostProcessor as(String username)
  {
    return user(userDetailsService.loadUserByUsername(username));
  }

  private static String body(String discipline, String holdColour, long gradeId)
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
