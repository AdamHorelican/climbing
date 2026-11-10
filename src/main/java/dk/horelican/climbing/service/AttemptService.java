package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Attempt;

import java.util.List;
import java.util.UUID;

/**
 * Attempts are private: every method works on the given user's own attempts only. Another user's attempt is reported
 * as AttemptNotFoundException (404), never as "forbidden", so its existence is not revealed - also to the admin.
 */
public interface AttemptService
{

  /**
   * Logs an attempt on a route, idempotent per user and key. The attempt copies the route's current grade.
   * Throws RouteNotFoundException, RouteArchivedException (no new attempts on archived routes) or
   * InvalidAttemptException, checked in that order.
   */
  CreateResult<Attempt> create(String username, UUID idempotencyKey, Long routeId, AttemptAnswers answers);

  /** Throws AttemptNotFoundException if it does not exist or belongs to someone else. */
  Attempt findOwn(String username, Long attemptId);

  /** The user's attempts on a route (also archived), newest first. Throws RouteNotFoundException. */
  List<Attempt> historyOnRoute(String username, Long routeId);

  /**
   * All the user's attempts on all routes (archived too), newest first, one page at a time. cursor is null for the
   * first page, otherwise the nextCursor of the previous page. Throws InvalidCursorException for a bad cursor.
   */
  HistoryPage history(String username, int limit, String cursor);

  /** Changes the answers only. Throws AttemptNotFoundException or InvalidAttemptException. */
  Attempt update(String username, Long attemptId, AttemptAnswers answers);

  /** Throws AttemptNotFoundException if it does not exist or belongs to someone else. */
  void delete(String username, Long attemptId);

}
