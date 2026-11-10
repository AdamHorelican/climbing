package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.repository.GradeRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service public class GradeServiceImpl implements GradeService
{

  private final GradeRepository gradeRepository;

  public GradeServiceImpl(GradeRepository gradeRepository)
  {
    this.gradeRepository = gradeRepository;
  }

  @Override public List<Grade> findByDiscipline(Discipline discipline)
  {
    return gradeRepository.findByDisciplineOrderByRankAsc(discipline);
  }

}
