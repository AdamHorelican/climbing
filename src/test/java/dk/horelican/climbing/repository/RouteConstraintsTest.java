package dk.horelican.climbing.repository;

import dk.horelican.climbing.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

// Tests the route constraints directly with SQL, bypassing the service. Each test runs in its own transaction that
// is rolled back, so a row can never leak into other tests, even if a constraint were missing.
@Import(TestcontainersConfiguration.class) @SpringBootTest class RouteConstraintsTest
{

  private static final String INSERT = "INSERT INTO route (discipline, hold_colour, grade_id) VALUES (?, ?, ?)";

  @Autowired JdbcTemplate jdbcTemplate;

  @Test @Transactional void acceptsGradeOfTheSameDiscipline()
  {
    assertThat(jdbcTemplate.update(INSERT, "LEAD", "RED", gradeId("LEAD", "6a"))).isEqualTo(1);
  }

  @Test @Transactional void rejectsLeadRouteWithBoulderGrade()
  {
    long green = gradeId("BOULDER", "green");

    assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(INSERT, "LEAD", "RED", green));
  }

  @Test @Transactional void rejectsUnknownHoldColour()
  {
    long sixA = gradeId("LEAD", "6a");

    assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(INSERT, "LEAD", "CHARTREUSE", sixA));
  }

  @Test @Transactional void rejectsUnknownDiscipline()
  {
    long sixA = gradeId("LEAD", "6a");

    assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(INSERT, "SKIING", "RED", sixA));
  }

  private long gradeId(String discipline, String label)
  {
    return jdbcTemplate.queryForObject("SELECT id FROM grade WHERE discipline = ? AND label = ?", Long.class,
        discipline, label);
  }

}
