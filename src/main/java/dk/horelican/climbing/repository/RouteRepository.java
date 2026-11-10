package dk.horelican.climbing.repository;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.Route;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RouteRepository extends JpaRepository<Route, Long>
{

  /**
   * Active routes, newest first. Each filter is optional: null means "any". The id breaks ties between routes with
   * the same created_at, so the order never changes between requests. "join fetch" loads the grades in the same query.
   */
  @Query("select r from Route r join fetch r.grade g where r.archived = false"
      + " and (:discipline is null or r.discipline = :discipline)"
      + " and (:gradeId is null or g.id = :gradeId)"
      + " and (:holdColour is null or r.holdColour = :holdColour)"
      + " order by r.createdAt desc, r.id desc")
  List<Route> findActive(Discipline discipline, Long gradeId, HoldColour holdColour);

  /** Is there an active route with these values, other than the route with excludedId (null: exclude none)? */
  @Query("select count(r) > 0 from Route r where r.archived = false and r.discipline = :discipline"
      + " and r.holdColour = :holdColour and r.grade.id = :gradeId and (:excludedId is null or r.id <> :excludedId)")
  boolean existsActiveIdentical(Discipline discipline, HoldColour holdColour, Long gradeId, Long excludedId);

  /** Also finds archived routes. */
  @EntityGraph(attributePaths = "grade") Optional<Route> findWithGradeById(Long id);

}
