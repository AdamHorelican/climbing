package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.repository.GradeCount;
import dk.horelican.climbing.repository.GradeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StatsServiceImplTest
{

  private final GradeRepository gradeRepository = mock(GradeRepository.class);
  private final UserService userService = mock(UserService.class);
  private final StatsServiceImpl statsService = new StatsServiceImpl(gradeRepository, userService);

  // Hardest first, as the query returns them.
  private final GradeCount r7a = row("7a", 0);
  private final GradeCount r6c = row("6c", 2);
  private final GradeCount r6b = row("6b", 0);
  private final GradeCount r6a = row("6a", 1);
  private final GradeCount r5c = row("5c", 0);

  @Test void dropsZerosAboveTheHardestAndBelowTheEasiestSend()
  {
    assertThat(StatsServiceImpl.trimZeroEnds(List.of(r7a, r6c, r6b, r6a, r5c))).containsExactly(r6c, r6b, r6a);
  }

  @Test void keepsGapsWithZeroInBetween()
  {
    assertThat(StatsServiceImpl.trimZeroEnds(List.of(r6c, r6b, r6a))).containsExactly(r6c, r6b, r6a);
  }

  @Test void singleSendGivesOneRow()
  {
    assertThat(StatsServiceImpl.trimZeroEnds(List.of(r7a, r6a, r5c))).containsExactly(r6a);
  }

  @Test void noSendsGiveAnEmptyPyramid()
  {
    assertThat(StatsServiceImpl.trimZeroEnds(List.of(r7a, r6b, r5c))).isEmpty();
    assertThat(StatsServiceImpl.trimZeroEnds(List.of())).isEmpty();
  }

  @Test void pyramidCountsForTheCurrentUser()
  {
    AppUser anna = new AppUser("anna", "hash", Role.MEMBER);
    ReflectionTestUtils.setField(anna, "id", 7L);
    when(userService.findByUsername("anna")).thenReturn(anna);
    when(gradeRepository.countSuccessesPerGrade(7L, Discipline.LEAD)).thenReturn(List.of(r7a, r6c, r6b, r6a));

    assertThat(statsService.pyramid("anna", Discipline.LEAD)).containsExactly(r6c, r6b, r6a);
  }

  private static GradeCount row(String label, long count)
  {
    Grade grade = BeanUtils.instantiateClass(Grade.class);
    ReflectionTestUtils.setField(grade, "discipline", Discipline.LEAD);
    ReflectionTestUtils.setField(grade, "label", label);
    return new GradeCount(grade, count);
  }

}
