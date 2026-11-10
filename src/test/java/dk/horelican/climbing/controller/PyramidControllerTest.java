package dk.horelican.climbing.controller;

import com.jayway.jsonpath.JsonPath;
import dk.horelican.climbing.TestcontainersConfiguration;
import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET /api/v1/stats/pyramid. @Transactional: JDBC inserts and MockMvc requests share the test's transaction (same
 * thread) and are rolled back after each test. Attempts belong to users created here, so other rows never count.
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc @Transactional
class PyramidControllerTest
{

  @Autowired MockMvc mockMvc;
  @Autowired AppUserRepository appUserRepository;
  @Autowired UserDetailsService userDetailsService;
  @Autowired JdbcTemplate jdbcTemplate;

  private AppUser anna;
  private AppUser bob;

  @BeforeEach void setUp()
  {
    anna = appUserRepository.save(new AppUser("pyramid-anna", "hash", Role.MEMBER));
    bob = appUserRepository.save(new AppUser("pyramid-bob", "hash", Role.MEMBER));
  }

  // ---------- counting ----------

  @Test void countsSuccessfulAttemptsPerGradeHardestFirst() throws Exception
  {
    long route6a = leadRoute("RED", "6a");
    long route6b = leadRoute("RED", "6b");
    clean(anna, route6a);
    clean(anna, route6b);
    clean(anna, route6b);

    mockMvc.perform(get("/api/v1/stats/pyramid?discipline=LEAD").with(as(anna)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].grade.label").value("6b"))
        .andExpect(jsonPath("$[0].grade.rank").value(180))
        .andExpect(jsonPath("$[0].grade.id").value(gradeId("LEAD", "6b")))
        .andExpect(jsonPath("$[0].count").value(2))
        .andExpect(jsonPath("$[1].grade.label").value("6a+"))
        .andExpect(jsonPath("$[1].count").value(0))
        .andExpect(jsonPath("$[2].grade.label").value("6a"))
        .andExpect(jsonPath("$[2].count").value(1))
        .andExpect(jsonPath("$.length()").value(3));
  }

  @Test void aRouteSentThreeTimesCountsThree() throws Exception
  {
    long route = leadRoute("RED", "6a");
    clean(anna, route);
    clean(anna, route);
    clean(anna, route);

    assertThat(pyramid(anna, "LEAD")).containsExactly(Map.entry("6a", 3));
  }

  @Test void toppedWithBreaksAndNotToppedDoNotCount() throws Exception
  {
    long route = leadRoute("RED", "6a");
    lead(anna, route, "TOPPED_WITH_BREAKS", 1);
    lead(anna, route, "NOT_TOPPED", 0);

    assertThat(pyramid(anna, "LEAD")).isEmpty();
  }

  @Test void attemptsOnArchivedRoutesCount() throws Exception
  {
    long route = leadRoute("RED", "6a");
    clean(anna, route);
    jdbcTemplate.update("UPDATE route SET archived = true WHERE id = ?", route);

    assertThat(pyramid(anna, "LEAD")).containsExactly(Map.entry("6a", 1));
  }

  @Test void afterReGradingARouteOldSendsKeepTheirSnapshotGrade() throws Exception
  {
    long route = leadRoute("RED", "6a");
    clean(anna, route);

    mockMvc.perform(put("/api/v1/routes/" + route).with(as("test-admin")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"discipline\":\"LEAD\",\"holdColour\":\"RED\",\"gradeId\":" + gradeId("LEAD", "7a") + "}"))
        .andExpect(status().isOk());

    assertThat(pyramid(anna, "LEAD")).containsExactly(Map.entry("6a", 1));
  }

  @Test void gapsShowZeroAndNothingOutsideTheLowestAndHighestSend() throws Exception
  {
    clean(anna, leadRoute("RED", "6a"));
    clean(anna, leadRoute("RED", "6c"));

    assertThat(pyramid(anna, "LEAD")).containsExactly(
        Map.entry("6c", 1), Map.entry("6b+", 0), Map.entry("6b", 0), Map.entry("6a+", 0), Map.entry("6a", 1));
  }

  @Test void boulderPyramidCountsFinishedBoulders() throws Exception
  {
    long green = boulderRoute("RED", "green");
    long blue = boulderRoute("RED", "blue");
    boulder(anna, green, true);
    boulder(anna, green, false);
    boulder(anna, blue, true);

    assertThat(pyramid(anna, "BOULDER"))
        .containsExactly(Map.entry("blue", 1), Map.entry("yellow", 0), Map.entry("green", 1));
    assertThat(pyramid(anna, "LEAD")).isEmpty();
  }

  @Test void noSuccessesGiveAnEmptyList() throws Exception
  {
    mockMvc.perform(get("/api/v1/stats/pyramid?discipline=LEAD").with(as(anna)))
        .andExpect(status().isOk())
        .andExpect(content().json("[]"));
  }

  // ---------- privacy ----------

  @Test void anotherClimbersSendsNeverAppear() throws Exception
  {
    long route6a = leadRoute("RED", "6a");
    clean(anna, route6a);
    clean(bob, route6a);
    clean(bob, leadRoute("RED", "7a"));

    assertThat(pyramid(anna, "LEAD")).containsExactly(Map.entry("6a", 1));
  }

  // ---------- errors ----------

  @Test void missingDisciplineReturns400() throws Exception
  {
    mockMvc.perform(get("/api/v1/stats/pyramid").with(as(anna)))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test void invalidDisciplineReturns400() throws Exception
  {
    mockMvc.perform(get("/api/v1/stats/pyramid?discipline=TRAD").with(as(anna)))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test void anonymousGets401() throws Exception
  {
    mockMvc.perform(get("/api/v1/stats/pyramid?discipline=LEAD")).andExpect(status().isUnauthorized());
  }

  // ---------- helpers ----------

  /** Grade label -> count, in response order (hardest first). */
  private Map<String, Integer> pyramid(AppUser climber, String discipline) throws Exception
  {
    String json = mockMvc.perform(get("/api/v1/stats/pyramid?discipline=" + discipline).with(as(climber)))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    List<String> labels = JsonPath.read(json, "$[*].grade.label");
    List<Integer> counts = JsonPath.read(json, "$[*].count");
    Map<String, Integer> result = new LinkedHashMap<>();
    for (int i = 0; i < labels.size(); i++)
    {
      result.put(labels.get(i), counts.get(i));
    }
    return result;
  }

  private long leadRoute(String colour, String grade)
  {
    return insertRoute("LEAD", colour, gradeId("LEAD", grade));
  }

  private long boulderRoute(String colour, String grade)
  {
    return insertRoute("BOULDER", colour, gradeId("BOULDER", grade));
  }

  private long insertRoute(String discipline, String colour, long gradeId)
  {
    return jdbcTemplate.queryForObject(
        "INSERT INTO route (discipline, hold_colour, grade_id) VALUES (?, ?, ?) RETURNING id", Long.class,
        discipline, colour, gradeId);
  }

  private void clean(AppUser climber, long routeId)
  {
    lead(climber, routeId, "CLEAN", 0);
  }

  // The grade snapshot is copied from the route, as the service does when logging.
  private void lead(AppUser climber, long routeId, String outcome, int breaks)
  {
    jdbcTemplate.update("INSERT INTO attempt (user_id, route_id, discipline, grade_id, lead_outcome, breaks,"
            + " felt_difficulty) SELECT ?, id, 'LEAD', grade_id, ?, ?, 'EASY' FROM route WHERE id = ?",
        climber.getId(), outcome, breaks, routeId);
  }

  private void boulder(AppUser climber, long routeId, boolean finished)
  {
    jdbcTemplate.update("INSERT INTO attempt (user_id, route_id, discipline, grade_id, boulder_finished, tries,"
            + " felt_difficulty) SELECT ?, id, 'BOULDER', grade_id, ?, 1, 'EASY' FROM route WHERE id = ?",
        climber.getId(), finished, routeId);
  }

  private long gradeId(String discipline, String label)
  {
    return jdbcTemplate.queryForObject("SELECT id FROM grade WHERE discipline = ? AND label = ?", Long.class,
        discipline, label);
  }

  private RequestPostProcessor as(AppUser climber)
  {
    return as(climber.getUsername());
  }

  private RequestPostProcessor as(String username)
  {
    return user(userDetailsService.loadUserByUsername(username));
  }

}
