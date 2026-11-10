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

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET /api/v1/attempts (History screen). @Transactional: the JDBC inserts and the MockMvc requests share the test's
 * transaction (same thread) and are rolled back after each test. Attempts get explicit attempted_at values, so order
 * and session dates are exact. Attempts belong to users created here, so other test classes' rows never show up.
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc @Transactional
class HistoryControllerTest
{

  @Autowired MockMvc mockMvc;
  @Autowired AppUserRepository appUserRepository;
  @Autowired UserDetailsService userDetailsService;
  @Autowired JdbcTemplate jdbcTemplate;

  private AppUser anna;
  private AppUser bob;
  private long lead6a;
  private long leadRoute;
  private long archivedRoute;

  @BeforeEach void setUp()
  {
    anna = appUserRepository.save(new AppUser("history-anna", "hash", Role.MEMBER));
    bob = appUserRepository.save(new AppUser("history-bob", "hash", Role.MEMBER));
    lead6a = gradeId("LEAD", "6a");
    leadRoute = insertRoute("RED", false);
    archivedRoute = insertRoute("BLUE", true);
  }

  // ---------- content and order ----------

  @Test void itemsHaveAttemptRouteGradeAndSessionDate() throws Exception
  {
    long id = insertAttempt(anna, leadRoute, "2026-11-10T18:00:00Z");

    mockMvc.perform(get("/api/v1/attempts").with(as(anna)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].id").value(id))
        .andExpect(jsonPath("$.items[0].discipline").value("LEAD"))
        .andExpect(jsonPath("$.items[0].attemptedAt").value("2026-11-10T18:00:00Z"))
        .andExpect(jsonPath("$.items[0].sessionDate").value("2026-11-10"))
        .andExpect(jsonPath("$.items[0].leadOutcome").value("NOT_TOPPED"))
        .andExpect(jsonPath("$.items[0].feltDifficulty").value("EASY"))
        .andExpect(jsonPath("$.items[0].route.id").value(leadRoute))
        .andExpect(jsonPath("$.items[0].route.discipline").value("LEAD"))
        .andExpect(jsonPath("$.items[0].route.holdColour").value("RED"))
        .andExpect(jsonPath("$.items[0].route.archived").value(false))
        .andExpect(jsonPath("$.items[0].grade.label").value("6a"))
        .andExpect(jsonPath("$.nextCursor").isEmpty());
  }

  @Test void newestFirstAcrossAllRoutes() throws Exception
  {
    long oldest = insertAttempt(anna, leadRoute, "2026-11-08T18:00:00Z");
    long newest = insertAttempt(anna, archivedRoute, "2026-11-10T18:00:00Z");
    long middle = insertAttempt(anna, leadRoute, "2026-11-09T18:00:00Z");

    assertThat(allIds(anna, 50)).containsExactly(newest, middle, oldest);
  }

  @Test void attemptsOnArchivedRoutesAreIncluded() throws Exception
  {
    insertAttempt(anna, archivedRoute, "2026-11-10T18:00:00Z");

    mockMvc.perform(get("/api/v1/attempts").with(as(anna)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].route.id").value(archivedRoute))
        .andExpect(jsonPath("$.items[0].route.archived").value(true));
  }

  @Test void sameTimeIsOrderedByIdDescending() throws Exception
  {
    long first = insertAttempt(anna, leadRoute, "2026-11-10T18:00:00Z");
    long second = insertAttempt(anna, leadRoute, "2026-11-10T18:00:00Z");
    long third = insertAttempt(anna, leadRoute, "2026-11-10T18:00:00Z");

    assertThat(allIds(anna, 2)).containsExactly(third, second, first);
  }

  @Test void anotherClimbersAttemptsNeverAppear() throws Exception
  {
    long mine = insertAttempt(anna, leadRoute, "2026-11-10T18:00:00Z");
    insertAttempt(bob, leadRoute, "2026-11-10T19:00:00Z");
    insertAttempt(bob, archivedRoute, "2026-11-09T19:00:00Z");

    assertThat(allIds(anna, 1)).containsExactly(mine);
  }

  @Test void noAttemptsGivesAnEmptyLastPage() throws Exception
  {
    mockMvc.perform(get("/api/v1/attempts").with(as(anna)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isEmpty())
        .andExpect(jsonPath("$.nextCursor").isEmpty());
  }

  // ---------- paging ----------

  @Test void pagingWithLimit2ReturnsEveryItemOnceInOrder() throws Exception
  {
    List<Long> expected = new ArrayList<>();
    for (int day = 9; day >= 1; day--) // 9 attempts on 9 days, newest first -> 5 pages
    {
      expected.add(insertAttempt(anna, day % 2 == 0 ? leadRoute : archivedRoute, "2026-11-0" + day + "T18:00:00Z"));
    }

    // allIds checks that only the last page has nextCursor null.
    assertThat(allIds(anna, 2)).containsExactlyElementsOf(expected);
  }

  @Test void pagingIsStableWhenAnAttemptIsAddedMeanwhile() throws Exception
  {
    long a = insertAttempt(anna, leadRoute, "2026-11-10T18:00:00Z");
    long b = insertAttempt(anna, leadRoute, "2026-11-10T17:00:00Z");
    long c = insertAttempt(anna, leadRoute, "2026-11-10T16:00:00Z");
    long d = insertAttempt(anna, leadRoute, "2026-11-10T15:00:00Z");

    String first = page(anna, "?limit=2");
    insertAttempt(anna, leadRoute, "2026-11-10T19:00:00Z"); // logged while the climber reads page 1
    String second = page(anna, "?limit=2&cursor=" + JsonPath.read(first, "$.nextCursor"));

    assertThat(ids(first)).containsExactly(a, b);
    assertThat(ids(second)).containsExactly(c, d);
  }

  @Test void oneSessionOfFiveAttemptsSplitOverPagesKeepsOneSessionDate() throws Exception
  {
    List<Long> expected = new ArrayList<>();
    for (int hour = 20; hour >= 16; hour--) // 5 attempts on 10 November, Copenhagen winter time (UTC+1)
    {
      expected.add(insertAttempt(anna, leadRoute, "2026-11-10T" + hour + ":00:00Z"));
    }

    List<Long> ids = new ArrayList<>();
    List<String> dates = new ArrayList<>();
    String cursor = null;
    do
    {
      String json = page(anna, "?limit=2" + (cursor == null ? "" : "&cursor=" + cursor));
      ids.addAll(ids(json));
      dates.addAll(JsonPath.read(json, "$.items[*].sessionDate"));
      cursor = JsonPath.read(json, "$.nextCursor");
    }
    while (cursor != null);

    assertThat(ids).containsExactlyElementsOf(expected);
    assertThat(dates).hasSize(5).containsOnly("2026-11-10");
  }

  // ---------- sessions (Copenhagen days) ----------

  @Test void morningAndEveningOnTheSameDayAreOneSession() throws Exception
  {
    insertAttempt(anna, leadRoute, "2026-11-10T08:00:00Z"); // 09:00 Copenhagen
    insertAttempt(anna, leadRoute, "2026-11-10T18:00:00Z"); // 19:00 Copenhagen

    assertThat(sessionDates(anna)).containsExactly("2026-11-10", "2026-11-10");
  }

  @Test void twoDaysAreTwoSessions() throws Exception
  {
    insertAttempt(anna, leadRoute, "2026-11-09T18:00:00Z");
    insertAttempt(anna, leadRoute, "2026-11-10T18:00:00Z");

    assertThat(sessionDates(anna)).containsExactly("2026-11-10", "2026-11-09");
  }

  @Test void lateEveningInSummerHasTheCopenhagenDate() throws Exception
  {
    insertAttempt(anna, leadRoute, "2026-07-15T21:30:00Z"); // 23:30 CEST on 15 July
    insertAttempt(anna, leadRoute, "2026-07-15T22:30:00Z"); // 00:30 CEST on 16 July (UTC date is still 15 July)

    assertThat(sessionDates(anna)).containsExactly("2026-07-16", "2026-07-15");
  }

  @Test void lateEveningInWinterHasTheCopenhagenDate() throws Exception
  {
    insertAttempt(anna, leadRoute, "2026-11-10T22:30:00Z"); // 23:30 CET on 10 November
    insertAttempt(anna, leadRoute, "2026-11-10T23:30:00Z"); // 00:30 CET on 11 November (UTC date is still 10th)

    assertThat(sessionDates(anna)).containsExactly("2026-11-11", "2026-11-10");
  }

  // ---------- errors ----------

  @Test void invalidCursorReturns400() throws Exception
  {
    mockMvc.perform(get("/api/v1/attempts?cursor=garbage!").with(as(anna)))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").isString());
  }

  @Test void limitBelow1Returns400() throws Exception
  {
    mockMvc.perform(get("/api/v1/attempts?limit=0").with(as(anna)))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test void limitAbove50Returns400() throws Exception
  {
    mockMvc.perform(get("/api/v1/attempts?limit=51").with(as(anna)))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test void anonymousGets401() throws Exception
  {
    mockMvc.perform(get("/api/v1/attempts")).andExpect(status().isUnauthorized());
  }

  // ---------- helpers ----------

  /** Walks all pages; every page but the last must have a nextCursor, the last must not. */
  private List<Long> allIds(AppUser climber, int limit) throws Exception
  {
    List<Long> ids = new ArrayList<>();
    String cursor = null;
    int pages = 0;
    do
    {
      String json = page(climber, "?limit=" + limit + (cursor == null ? "" : "&cursor=" + cursor));
      List<Long> pageIds = ids(json);
      assertThat(pageIds).hasSizeLessThanOrEqualTo(limit);
      ids.addAll(pageIds);
      cursor = JsonPath.read(json, "$.nextCursor");
      assertThat(++pages).as("too many pages").isLessThan(100);
    }
    while (cursor != null);
    return ids;
  }

  private List<String> sessionDates(AppUser climber) throws Exception
  {
    return JsonPath.read(page(climber, ""), "$.items[*].sessionDate");
  }

  private String page(AppUser climber, String query) throws Exception
  {
    return mockMvc.perform(get("/api/v1/attempts" + query).with(as(climber)))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
  }

  private static List<Long> ids(String json)
  {
    List<Number> ids = JsonPath.read(json, "$.items[*].id");
    return ids.stream().map(Number::longValue).toList();
  }

  private long insertRoute(String colour, boolean archived)
  {
    return jdbcTemplate.queryForObject("INSERT INTO route (discipline, hold_colour, grade_id, archived)"
        + " VALUES ('LEAD', ?, ?, ?) RETURNING id", Long.class, colour, lead6a, archived);
  }

  private long insertAttempt(AppUser climber, long routeId, String attemptedAt)
  {
    return jdbcTemplate.queryForObject("INSERT INTO attempt (user_id, route_id, discipline, grade_id, lead_outcome,"
            + " breaks, felt_difficulty, attempted_at) VALUES (?, ?, 'LEAD', ?, 'NOT_TOPPED', 0, 'EASY', ?)"
            + " RETURNING id", Long.class, climber.getId(), routeId, lead6a,
        Timestamp.from(Instant.parse(attemptedAt)));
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
