package dk.horelican.climbing.repository;

/** One row of AttemptRepository.findProgressByUserId: a route the user attempted, and whether any attempt succeeded. */
public interface RouteProgress
{

  Long getRouteId();

  /** 1 if at least one attempt was successful, otherwise 0. */
  Integer getFinished();

}
