package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;

import java.util.List;

public interface GradeService
{

  /** All grades of one discipline, easiest first. */
  List<Grade> findByDiscipline(Discipline discipline);

}
