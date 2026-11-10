package dk.horelican.climbing.service;

import dk.horelican.climbing.dto.HealthResponse;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HealthServiceImplTest
{

  private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
  private final HealthServiceImpl healthService = new HealthServiceImpl(jdbcTemplate);

  @Test void checkReturnsUpWhenQuerySucceeds()
  {
    when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);

    assertEquals(new HealthResponse("UP", "UP"), healthService.check());
  }

  @Test void checkReturnsDownWhenQueryFails()
  {
    when(jdbcTemplate.queryForObject("SELECT 1", Integer.class))
        .thenThrow(new DataAccessResourceFailureException("connection refused"));

    assertEquals(new HealthResponse("DOWN", "DOWN"), healthService.check());
  }

}
