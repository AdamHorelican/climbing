package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.repository.GradeCount;
import dk.horelican.climbing.repository.GradeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service public class StatsServiceImpl implements StatsService
{

  private final GradeRepository gradeRepository;
  private final UserService userService;

  public StatsServiceImpl(GradeRepository gradeRepository, UserService userService)
  {
    this.gradeRepository = gradeRepository;
    this.userService = userService;
  }

  @Override @Transactional(readOnly = true) public List<GradeCount> pyramid(String username, Discipline discipline)
  {
    Long userId = userService.findByUsername(username).getId();
    return trimZeroEnds(gradeRepository.countSuccessesPerGrade(userId, discipline));
  }

  /**
   * The query returns every grade of the discipline. The pyramid only spans the user's range: grades with 0 above the
   * hardest and below the easiest success are dropped, gaps in between stay. No success at all gives an empty list.
   */
  static List<GradeCount> trimZeroEnds(List<GradeCount> rows)
  {
    int first = 0;
    while (first < rows.size() && rows.get(first).count() == 0)
    {
      first++;
    }
    int last = rows.size() - 1;
    while (last >= first && rows.get(last).count() == 0)
    {
      last--;
    }
    return List.copyOf(rows.subList(first, last + 1));
  }

}
