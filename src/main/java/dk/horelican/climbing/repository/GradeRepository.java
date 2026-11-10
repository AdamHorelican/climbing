package dk.horelican.climbing.repository;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GradeRepository extends JpaRepository<Grade, Long>
{

  List<Grade> findByDisciplineOrderByRankAsc(Discipline discipline);

}
