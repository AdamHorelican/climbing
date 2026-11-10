package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.repository.GradeCount;

import java.util.List;

/** Statistics on the given user's own attempts only. */
public interface StatsService
{

  /**
   * The grade pyramid: successful attempts per grade, hardest first, from the user's hardest to easiest grade with
   * at least one success. Grades in between with 0 are included. Empty if the user has no successes.
   */
  List<GradeCount> pyramid(String username, Discipline discipline);

}
