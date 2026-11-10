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

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * "myStatus" on the route list and the myStatus filter. @Transactional: the JDBC inserts and the MockMvc requests run
 * in the test's transaction (same thread), which is rolled back after each test, so no row can leak into other tests.
 * Other test classes may leave active routes behind, so assertions only look at the routes created here.
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc @Transactional
class RouteStatusControllerTest
{

  @Autowired MockMvc mockMvc;
  @Autowired AppUserRepository appUserRepository;
  @Autowired UserDetailsService userDetailsService;
  @Autowired JdbcTemplate jdbcTemplate;

  private AppUser anna;
  private AppUser bob;
  private long lead6a;
  private long boulderGreen;
  private final Set<Long> myRoutes = new HashSet<>();

  @BeforeEach void setUp()
  {
    anna = appUserRepository.save(new AppUser("status-anna", "hash", Role.MEMBER));
    bob = appUserRepository.save(new AppUser("status-bob", "hash", Role.MEMBER));
    lead6a = gradeId("LEAD", "6a");
    boulderGreen = gradeId("BOULDER", "green");
  }

  // ---------- the three statuses, lead and boulder ----------

  @Test void leadRouteWithoutAttemptsIsNotTried() throws Exception
  {
    long route = insertRoute("LEAD", "RED", lead6a);

    assertThat(statuses(anna)).containsEntry(route, "NOT_TRIED");
  }

  @Test void leadRouteWithOnlyFailedAttemptsIsTried() throws Exception
  {
    long route = insertRoute("LEAD", "RED", lead6a);
    insertLead(anna, route, "NOT_TOPPED", 2);
    insertLead(anna, route, "NOT_TOPPED", 0);

    assertThat(statuses(anna)).containsEntry(route, "TRIED");
  }

  @Test void leadRouteToppedOnlyWithBreaksIsTriedNotFinished() throws Exception
  {
    long route = insertRoute("LEAD", "RED", lead6a);
    insertLead(anna, route, "TOPPED_WITH_BREAKS", 1);
    insertLead(anna, route, "TOPPED_WITH_BREAKS", 3);

    assertThat(statuses(anna)).containsEntry(route, "TRIED");
  }

  @Test void leadRouteWithOneCleanAmongFailuresIsFinished() throws Exception
  {
    long route = insertRoute("LEAD", "RED", lead6a);
    insertLead(anna, route, "NOT_TOPPED", 1);
    insertLead(anna, route, "TOPPED_WITH_BREAKS", 2);
    insertLead(anna, route, "CLEAN", 0);
    insertLead(anna, route, "NOT_TOPPED", 0);

    assertThat(statuses(anna)).containsEntry(route, "FINISHED");
  }

  @Test void boulderWithoutAttemptsIsNotTried() throws Exception
  {
    long route = insertRoute("BOULDER", "RED", boulderGreen);

    assertThat(statuses(anna)).containsEntry(route, "NOT_TRIED");
  }

  @Test void boulderNeverFinishedIsTried() throws Exception
  {
    long route = insertRoute("BOULDER", "RED", boulderGreen);
    insertBoulder(anna, route, false);
    insertBoulder(anna, route, false);

    assertThat(statuses(anna)).containsEntry(route, "TRIED");
  }

  @Test void boulderFinishedOnceAmongFailuresIsFinished() throws Exception
  {
    long route = insertRoute("BOULDER", "RED", boulderGreen);
    insertBoulder(anna, route, false);
    insertBoulder(anna, route, true);
    insertBoulder(anna, route, false);

    assertThat(statuses(anna)).containsEntry(route, "FINISHED");
  }

  // ---------- privacy ----------

  @Test void anotherClimbersAttemptsNeverChangeMyStatuses() throws Exception
  {
    long untouched = insertRoute("LEAD", "RED", lead6a);
    long triedByMe = insertRoute("LEAD", "BLUE", lead6a);
    insertLead(bob, untouched, "CLEAN", 0);
    insertLead(anna, triedByMe, "NOT_TOPPED", 0);
    insertLead(bob, triedByMe, "CLEAN", 0);

    assertThat(statuses(anna)).containsEntry(untouched, "NOT_TRIED").containsEntry(triedByMe, "TRIED");
    assertThat(statuses(bob)).containsEntry(untouched, "FINISHED").containsEntry(triedByMe, "FINISHED");
  }

  // ---------- the myStatus filter ----------

  @Test void filterByStatusAlone() throws Exception
  {
    long notTried = insertRoute("LEAD", "RED", lead6a);
    long tried = insertRoute("LEAD", "BLUE", lead6a);
    long finished = insertRoute("BOULDER", "RED", boulderGreen);
    insertLead(anna, tried, "TOPPED_WITH_BREAKS", 1);
    insertBoulder(anna, finished, true);

    assertThat(statuses(anna, "?myStatus=NOT_TRIED")).containsOnlyKeys(notTried);
    assertThat(statuses(anna, "?myStatus=TRIED")).containsOnlyKeys(tried);
    assertThat(statuses(anna, "?myStatus=FINISHED")).containsOnlyKeys(finished);
  }

  @Test void filterByStatusCombinedWithOtherFilters() throws Exception
  {
    long leadRed = insertRoute("LEAD", "RED", lead6a);
    long leadBlue = insertRoute("LEAD", "BLUE", lead6a);
    long boulderRed = insertRoute("BOULDER", "RED", boulderGreen);
    insertBoulder(anna, insertRoute("BOULDER", "BLUE", boulderGreen), true);

    assertThat(statuses(anna, "?myStatus=NOT_TRIED&discipline=LEAD")).containsOnlyKeys(leadRed, leadBlue);
    assertThat(statuses(anna, "?myStatus=NOT_TRIED&holdColour=RED")).containsOnlyKeys(leadRed, boulderRed);
    assertThat(statuses(anna, "?myStatus=NOT_TRIED&discipline=LEAD&gradeId=" + lead6a + "&holdColour=BLUE"))
        .containsOnlyKeys(leadBlue);
    assertThat(statuses(anna, "?myStatus=FINISHED&discipline=LEAD")).isEmpty();
  }

  @Test void invalidStatusReturns400() throws Exception
  {
    mockMvc.perform(get("/api/v1/routes?myStatus=DONE").with(as(anna)))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test void singleRouteHasNoStatus() throws Exception
  {
    long route = insertRoute("LEAD", "RED", lead6a);

    mockMvc.perform(get("/api/v1/routes/" + route).with(as(anna)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.myStatus").isEmpty());
  }

  // ---------- helpers ----------

  private Map<Long, String> statuses(AppUser climber) throws Exception
  {
    return statuses(climber, "");
  }

  /** Route id -> myStatus, in list order, for the routes created in this test only. */
  private Map<Long, String> statuses(AppUser climber, String query) throws Exception
  {
    String json = mockMvc.perform(get("/api/v1/routes" + query).with(as(climber)))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    List<Number> ids = JsonPath.read(json, "$[*].id");
    List<String> statuses = JsonPath.read(json, "$[*].myStatus");
    Map<Long, String> result = new LinkedHashMap<>();
    for (int i = 0; i < ids.size(); i++)
    {
      if (myRoutes.contains(ids.get(i).longValue()))
      {
        result.put(ids.get(i).longValue(), statuses.get(i));
      }
    }
    return result;
  }

  private long insertRoute(String discipline, String colour, long gradeId)
  {
    long id = jdbcTemplate.queryForObject(
        "INSERT INTO route (discipline, hold_colour, grade_id) VALUES (?, ?, ?) RETURNING id", Long.class,
        discipline, colour, gradeId);
    myRoutes.add(id);
    return id;
  }

  private void insertLead(AppUser climber, long routeId, String outcome, int breaks)
  {
    jdbcTemplate.update("INSERT INTO attempt (user_id, route_id, discipline, grade_id, lead_outcome, breaks,"
        + " felt_difficulty) VALUES (?, ?, 'LEAD', ?, ?, ?, 'EASY')", climber.getId(), routeId, lead6a, outcome, breaks);
  }

  private void insertBoulder(AppUser climber, long routeId, boolean finished)
  {
    jdbcTemplate.update("INSERT INTO attempt (user_id, route_id, discipline, grade_id, boulder_finished, tries,"
            + " felt_difficulty) VALUES (?, ?, 'BOULDER', ?, ?, 1, 'EASY')", climber.getId(), routeId, boulderGreen,
        finished);
  }

  private long gradeId(String discipline, String label)
  {
    return jdbcTemplate.queryForObject("SELECT id FROM grade WHERE discipline = ? AND label = ?", Long.class,
        discipline, label);
  }

  private RequestPostProcessor as(AppUser climber)
  {
    return user(userDetailsService.loadUserByUsername(climber.getUsername()));
  }

}
