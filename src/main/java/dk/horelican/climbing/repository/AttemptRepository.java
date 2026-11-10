package dk.horelican.climbing.repository;

import dk.horelican.climbing.model.Attempt;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Every read takes the user id: attempts are private, so there is deliberately no "find by id" alone. */
public interface AttemptRepository extends JpaRepository<Attempt, Long>
{

  @EntityGraph(attributePaths = "grade") Optional<Attempt> findByIdAndUserId(Long id, Long userId);

  /** Newest first; the id breaks ties between attempts with the same time, so the order never changes. */
  @EntityGraph(attributePaths = "grade")
  List<Attempt> findByUserIdAndRouteIdOrderByAttemptedAtDescIdDesc(Long userId, Long routeId);

  /** Across all users. Only used for the route rule "discipline can't change once attempted"; never exposed. */
  boolean existsByRouteId(Long routeId);

  /**
   * One row per route the user has attempted, for the whole route list in ONE query (no query per route). An attempt
   * is successful when a lead ends CLEAN or a boulder is finished; TOPPED_WITH_BREAKS is not. Routes without
   * attempts have no row.
   */
  @Query("select a.route.id as routeId,"
      + " max(case when a.leadOutcome = dk.horelican.climbing.model.LeadOutcome.CLEAN or a.boulderFinished = true"
      + " then 1 else 0 end) as finished"
      + " from Attempt a where a.userId = :userId group by a.route.id")
  List<RouteProgress> findProgressByUserId(Long userId);

  /**
   * First page of the user's history on all routes (archived too), newest first. Route and grade come in the same
   * query, so a page is one SELECT however many items it has.
   */
  @Query("select a from Attempt a join fetch a.route join fetch a.grade where a.userId = :userId"
      + " order by a.attemptedAt desc, a.id desc")
  List<Attempt> findHistory(Long userId, Limit limit);

  /**
   * The page after the attempt (attemptedAt, id), in the same order (keyset pagination). Attempts logged meanwhile
   * are newer, so they sort before the cursor and never shift later pages.
   */
  @Query("select a from Attempt a join fetch a.route join fetch a.grade where a.userId = :userId"
      + " and (a.attemptedAt < :attemptedAt or (a.attemptedAt = :attemptedAt and a.id < :id))"
      + " order by a.attemptedAt desc, a.id desc")
  List<Attempt> findHistoryAfter(Long userId, Instant attemptedAt, Long id, Limit limit);

}
