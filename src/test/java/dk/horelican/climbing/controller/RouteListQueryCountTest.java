package dk.horelican.climbing.controller;

import com.jayway.jsonpath.JsonPath;
import dk.horelican.climbing.TestcontainersConfiguration;
import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.AppUserRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The route list computes every route's status without one query per route (no N+1): the number of SQL statements
 * Hibernate prepares for GET /api/v1/routes is the same for 3 and for 30 routes.
 * Own Spring context (Hibernate statistics switched on), so it also gets its own database container.
 * Not @Transactional on purpose: a shared persistence context could hide lazy loads behind its cache. The rows are
 * removed in @AfterEach instead.
 */
@Import(TestcontainersConfiguration.class) @AutoConfigureMockMvc @SpringBootTest(properties = {
    "spring.jpa.properties.hibernate.generate_statistics=true",
    "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN"})
class RouteListQueryCountTest
{

  @Autowired MockMvc mockMvc;
  @Autowired AppUserRepository appUserRepository;
  @Autowired UserDetailsService userDetailsService;
  @Autowired JdbcTemplate jdbcTemplate;
  @Autowired EntityManagerFactory entityManagerFactory;

  private AppUser anna;
  private List<Long> leadGrades;
  private final List<Long> routeIds = new ArrayList<>();

  @BeforeEach void setUp()
  {
    anna = appUserRepository.save(new AppUser("count-anna", "hash", Role.MEMBER));
    leadGrades = jdbcTemplate.queryForList("SELECT id FROM grade WHERE discipline = 'LEAD' ORDER BY rank", Long.class);
  }

  @AfterEach void tearDown()
  {
    jdbcTemplate.update("DELETE FROM attempt WHERE user_id = ?", anna.getId());
    for (Long routeId : routeIds)
    {
      jdbcTemplate.update("DELETE FROM route WHERE id = ?", routeId);
    }
    jdbcTemplate.update("DELETE FROM app_user WHERE id = ?", anna.getId());
  }

  @Test void queryCountIsTheSameFor3And30Routes() throws Exception
  {
    addRoutesWithAttempts(3);
    long statementsFor3 = statementsForRouteList(3);

    addRoutesWithAttempts(27);
    long statementsFor30 = statementsForRouteList(30);

    assertThat(statementsFor3).as("statistics must be on").isPositive();
    assertThat(statementsFor30).isEqualTo(statementsFor3);
  }

  // ---------- helpers ----------

  private long statementsForRouteList(int expectedRoutes) throws Exception
  {
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.clear();
    String json = mockMvc.perform(get("/api/v1/routes")
            .with(user(userDetailsService.loadUserByUsername(anna.getUsername()))))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    long statements = statistics.getPrepareStatementCount();

    // Every route came back with its status.
    List<Number> ids = JsonPath.read(json, "$[*].id");
    List<String> statuses = JsonPath.read(json, "$[*].myStatus");
    assertThat(ids.stream().map(Number::longValue).filter(routeIds::contains)).hasSize(expectedRoutes);
    assertThat(statuses).doesNotContainNull();
    return statements;
  }

  // Each route gets a different (colour, grade), because only one active route may have the same values.
  private void addRoutesWithAttempts(int count)
  {
    for (int i = 0; i < count; i++)
    {
      int n = routeIds.size();
      HoldColour colour = HoldColour.values()[n % HoldColour.values().length];
      long gradeId = leadGrades.get(n / HoldColour.values().length);
      long routeId = jdbcTemplate.queryForObject(
          "INSERT INTO route (discipline, hold_colour, grade_id) VALUES ('LEAD', ?, ?) RETURNING id", Long.class,
          colour.name(), gradeId);
      routeIds.add(routeId);
      // Alternate tried / finished, so the statuses really come from attempts.
      String outcome = n % 2 == 0 ? "NOT_TOPPED" : "CLEAN";
      jdbcTemplate.update("INSERT INTO attempt (user_id, route_id, discipline, grade_id, lead_outcome, breaks,"
          + " felt_difficulty) VALUES (?, ?, 'LEAD', ?, ?, 0, 'EASY')", anna.getId(), routeId, gradeId, outcome);
    }
  }

}
