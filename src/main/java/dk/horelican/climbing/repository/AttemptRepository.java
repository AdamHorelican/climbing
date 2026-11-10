package dk.horelican.climbing.repository;

import dk.horelican.climbing.model.Attempt;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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

}
