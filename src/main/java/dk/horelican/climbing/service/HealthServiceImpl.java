package dk.horelican.climbing.service;

import dk.horelican.climbing.dto.HealthResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service public class HealthServiceImpl implements HealthService
{

  static final String UP = "UP";
  static final String DOWN = "DOWN";

  private final JdbcTemplate jdbcTemplate;

  public HealthServiceImpl(JdbcTemplate jdbcTemplate)
  {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override public HealthResponse check()
  {
    try
    {
      jdbcTemplate.queryForObject("SELECT 1", Integer.class);
      return new HealthResponse(UP, UP);
    }
    catch (DataAccessException e)
    {
      // The app cannot do anything useful without its database, so the overall status is DOWN too.
      return new HealthResponse(DOWN, DOWN);
    }
  }

}
