package dk.horelican.climbing.repository;

import dk.horelican.climbing.TestcontainersConfiguration;
import dk.horelican.climbing.model.Attempt;
import dk.horelican.climbing.model.FeltDifficulty;
import dk.horelican.climbing.model.LeadOutcome;
import dk.horelican.climbing.model.Route;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The entity reads the generated "successful" column (V10) and never writes it: saving through JPA works, and the
 * value is read back after insert and after an answer change. Each test is rolled back.
 */
@Import(TestcontainersConfiguration.class) @SpringBootTest @Transactional class AttemptMappingTest
{

  @Autowired AttemptRepository attemptRepository;
  @Autowired RouteRepository routeRepository;
  @Autowired JdbcTemplate jdbcTemplate;

  private long userId;
  private Route route;

  @BeforeEach void setUp()
  {
    userId = jdbcTemplate.queryForObject("SELECT id FROM app_user WHERE username = 'test-admin'", Long.class);
    long gradeId = jdbcTemplate.queryForObject("SELECT id FROM grade WHERE discipline = 'LEAD' AND label = '6a'",
        Long.class);
    long routeId = jdbcTemplate.queryForObject(
        "INSERT INTO route (discipline, hold_colour, grade_id) VALUES ('LEAD', 'ORANGE', ?) RETURNING id", Long.class,
        gradeId);
    route = routeRepository.findWithGradeById(routeId).orElseThrow();
  }

  @Test void savedCleanAttemptIsSuccessful()
  {
    Attempt attempt = attemptRepository.saveAndFlush(
        new Attempt(userId, route, LeadOutcome.CLEAN, 0, null, null, null, FeltDifficulty.EASY, null));

    assertThat(attempt.isSuccessful()).isTrue();
  }

  @Test void changingTheAnswersIsReadBack()
  {
    Attempt attempt = attemptRepository.saveAndFlush(
        new Attempt(userId, route, LeadOutcome.CLEAN, 0, null, null, null, FeltDifficulty.EASY, null));

    attempt.changeAnswers(LeadOutcome.NOT_TOPPED, 0, null, null, null, FeltDifficulty.EASY, null);
    attemptRepository.flush();

    assertThat(attempt.isSuccessful()).isFalse();
  }

}
