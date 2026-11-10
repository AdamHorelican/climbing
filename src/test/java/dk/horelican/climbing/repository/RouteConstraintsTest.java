package dk.horelican.climbing.repository;

import dk.horelican.climbing.TestcontainersConfiguration;
import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.Route;
import org.hibernate.exception.ConstraintViolationException;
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
  @Autowired RouteRepository routeRepository;
  @Autowired GradeRepository gradeRepository;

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

  @Test @Transactional void rejectsSecondIdenticalActiveRoute()
  {
    long sixA = gradeId("LEAD", "6a");
    jdbcTemplate.update(INSERT, "LEAD", "PINK", sixA);

    assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(INSERT, "LEAD", "PINK", sixA));
  }

  @Test @Transactional void allowsIdenticalRouteWhenTheOtherIsArchived()
  {
    long sixA = gradeId("LEAD", "6a");
    jdbcTemplate.update(
        "INSERT INTO route (discipline, hold_colour, grade_id, archived) VALUES ('LEAD', 'PINK', ?, true)", sixA);

    assertThat(jdbcTemplate.update(INSERT, "LEAD", "PINK", sixA)).isEqualTo(1);
  }

  // RouteServiceImpl turns a violation of this index into a 409 by its name. This proves PostgreSQL + Hibernate
  // really report that name for the partial unique index (the service unit test can only fake the exception).
  @Test @Transactional void uniqueViolationThroughJpaCarriesTheIndexName()
  {
    Grade sixA = gradeRepository.findById(gradeId("LEAD", "6a")).orElseThrow();
    routeRepository.saveAndFlush(new Route(Discipline.LEAD, HoldColour.PINK, sixA));

    DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
        () -> routeRepository.saveAndFlush(new Route(Discipline.LEAD, HoldColour.PINK, sixA)));

    assertThat(e).hasCauseInstanceOf(ConstraintViolationException.class);
    assertThat(((ConstraintViolationException) e.getCause()).getConstraintName())
        .isEqualToIgnoringCase("uq_route_active_identity");
  }

  private long gradeId(String discipline, String label)
  {
    return jdbcTemplate.queryForObject("SELECT id FROM grade WHERE discipline = ? AND label = ?", Long.class,
        discipline, label);
  }

}
