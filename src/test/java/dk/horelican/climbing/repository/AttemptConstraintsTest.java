package dk.horelican.climbing.repository;

import dk.horelican.climbing.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The attempt rules, enforced by the database itself (V8), tested with plain SQL that bypasses the service.
 * Every test (including the setup rows) runs in its own transaction that is rolled back.
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest @Transactional class AttemptConstraintsTest
{

  private static final String INSERT = "INSERT INTO attempt (user_id, route_id, discipline, grade_id, lead_outcome,"
      + " breaks, limiter, boulder_finished, tries, felt_difficulty, note) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

  @Autowired JdbcTemplate jdbcTemplate;

  private long userId;
  private long lead6a;
  private long boulderGreen;
  private long leadRoute;
  private long boulderRoute;

  @BeforeEach void setUp()
  {
    userId = jdbcTemplate.queryForObject("SELECT id FROM app_user WHERE username = 'test-admin'", Long.class);
    lead6a = gradeId("LEAD", "6a");
    boulderGreen = gradeId("BOULDER", "green");
    leadRoute = insertRoute("LEAD", "ORANGE", lead6a);
    boulderRoute = insertRoute("BOULDER", "ORANGE", boulderGreen);
  }

  @Test void acceptsValidLeadAndBoulderRows()
  {
    assertThat(lead("CLEAN", 0, "STRENGTH")).isEqualTo(1);
    assertThat(lead("NOT_TOPPED", 0, null)).isEqualTo(1);
    assertThat(boulder(true, 3, null)).isEqualTo(1);
    assertThat(boulder(false, null, null)).isEqualTo(1);
  }

  @Test void rejectsLeadRowWithBoulderFields()
  {
    rejects(() -> insert(leadRoute, "LEAD", lead6a, "CLEAN", 0, null, true, null));
    rejects(() -> insert(leadRoute, "LEAD", lead6a, "CLEAN", 0, null, null, 2));
  }

  @Test void rejectsLeadRowWithoutOutcomeOrBreaks()
  {
    rejects(() -> insert(leadRoute, "LEAD", lead6a, null, 0, null, null, null));
    rejects(() -> insert(leadRoute, "LEAD", lead6a, "NOT_TOPPED", null, null, null, null));
  }

  @Test void rejectsBoulderRowWithLeadFields()
  {
    rejects(() -> insert(boulderRoute, "BOULDER", boulderGreen, "CLEAN", null, null, true, null));
    rejects(() -> insert(boulderRoute, "BOULDER", boulderGreen, null, 0, null, true, null));
    rejects(() -> boulder(true, null, "STRENGTH"));
  }

  @Test void rejectsBoulderRowWithoutFinished()
  {
    rejects(() -> boulder(null, 2, null));
  }

  @Test void rejectsBreaksThatContradictTheOutcome()
  {
    rejects(() -> lead("CLEAN", 1, null));
    rejects(() -> lead("TOPPED_WITH_BREAKS", 0, null));
  }

  @Test void rejectsOutOfRangeValues()
  {
    rejects(() -> lead("NOT_TOPPED", -1, null));
    rejects(() -> boulder(true, 0, null));
    rejects(() -> jdbcTemplate.update(INSERT, userId, leadRoute, "LEAD", lead6a, "CLEAN", 0, null, null, null,
        "EASY", "x".repeat(501)));
    rejects(() -> jdbcTemplate.update(INSERT, userId, leadRoute, "LEAD", lead6a, "CLEAN", 0, null, null, null,
        "SUPER_HARD", null));
  }

  @Test void rejectsDisciplineThatDoesNotMatchTheRoute()
  {
    // A boulder attempt on a lead route (fields and grade valid for boulder): the composite FK to route fails.
    rejects(() -> insert(leadRoute, "BOULDER", boulderGreen, null, null, null, true, null));
  }

  @Test void rejectsGradeSnapshotOfAnotherDiscipline()
  {
    rejects(() -> insert(leadRoute, "LEAD", boulderGreen, "CLEAN", 0, null, null, null));
  }

  // --- helpers ---

  private int lead(String outcome, Integer breaks, String limiter)
  {
    return insert(leadRoute, "LEAD", lead6a, outcome, breaks, limiter, null, null);
  }

  private int boulder(Boolean finished, Integer tries, String limiter)
  {
    return insert(boulderRoute, "BOULDER", boulderGreen, null, null, limiter, finished, tries);
  }

  private int insert(long routeId, String discipline, long gradeId, String outcome, Integer breaks, String limiter,
      Boolean finished, Integer tries)
  {
    return jdbcTemplate.update(INSERT, userId, routeId, discipline, gradeId, outcome, breaks, limiter, finished, tries,
        "EASY", null);
  }

  // After a failed statement PostgreSQL rejects everything else in the transaction ("transaction is aborted"), so each
  // check gets its own savepoint. Otherwise a second check in the same test would fail for the wrong reason.
  private void rejects(Executable insert)
  {
    jdbcTemplate.execute("SAVEPOINT before_insert");
    assertThrows(DataIntegrityViolationException.class, insert);
    jdbcTemplate.execute("ROLLBACK TO SAVEPOINT before_insert");
  }

  private long insertRoute(String discipline, String colour, long gradeId)
  {
    return jdbcTemplate.queryForObject(
        "INSERT INTO route (discipline, hold_colour, grade_id) VALUES (?, ?, ?) RETURNING id", Long.class,
        discipline, colour, gradeId);
  }

  private long gradeId(String discipline, String label)
  {
    return jdbcTemplate.queryForObject("SELECT id FROM grade WHERE discipline = ? AND label = ?", Long.class,
        discipline, label);
  }

}
