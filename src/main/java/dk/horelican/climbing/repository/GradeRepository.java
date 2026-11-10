package dk.horelican.climbing.repository;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface GradeRepository extends JpaRepository<Grade, Long>
{

  List<Grade> findByDisciplineOrderByRankAsc(Discipline discipline);

  /**
   * Every grade of the discipline, hardest first, with the user's number of successful attempts at it (0 included),
   * in ONE query. Counts by the attempt's grade SNAPSHOT, so re-grading a route later does not move old sends.
   * There is no condition on the route, so attempts on archived routes count too. Every successful attempt counts.
   */
  @Query("select new dk.horelican.climbing.repository.GradeCount(g, count(a))"
      + " from Grade g left join Attempt a on a.grade = g and a.userId = :userId and a.successful = true"
      + " where g.discipline = :discipline group by g order by g.rank desc")
  List<GradeCount> countSuccessesPerGrade(Long userId, Discipline discipline);

}
