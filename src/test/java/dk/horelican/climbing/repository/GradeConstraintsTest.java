package dk.horelican.climbing.repository;

import dk.horelican.climbing.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertThrows;

// Tests the database constraints directly with SQL. Each test runs in its own transaction that is
// rolled back, so a row can never leak into the seed data, even if a constraint were missing.
@Import(TestcontainersConfiguration.class) @SpringBootTest class GradeConstraintsTest
{

  private static final String INSERT = "INSERT INTO grade (discipline, label, rank) VALUES (?, ?, ?)";

  @Autowired JdbcTemplate jdbcTemplate;

  @Test @Transactional void rejectsDuplicateLabelWithinDiscipline()
  {
    assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(INSERT, "LEAD", "6a", 999));
  }

  @Test @Transactional void rejectsDuplicateRankWithinDiscipline()
  {
    assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(INSERT, "LEAD", "xx", 160));
  }

  @Test @Transactional void rejectsUnknownDiscipline()
  {
    assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(INSERT, "SKIING", "x", 1));
  }

}
