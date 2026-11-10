package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.repository.GradeRepository;
import dk.horelican.climbing.repository.RouteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RouteServiceImplTest
{

  private static final Long LEAD_6A = 13L;
  private static final Long BOULDER_GREEN = 28L;

  private final RouteRepository routeRepository = mock(RouteRepository.class);
  private final GradeRepository gradeRepository = mock(GradeRepository.class);
  private final IdempotencyService idempotencyService = mock(IdempotencyService.class);
  private final RouteServiceImpl routeService = new RouteServiceImpl(routeRepository, gradeRepository,
      idempotencyService);

  private final Grade lead6a = grade(LEAD_6A, Discipline.LEAD, "6a");
  private final Grade boulderGreen = grade(BOULDER_GREEN, Discipline.BOULDER, "green");

  // --- create ---

  @Test void createSavesRouteWithMatchingGradeUnderRouteFingerprint()
  {
    givenGrades();
    givenIdempotencyServiceRunsCreate();
    when(routeRepository.save(any(Route.class))).thenAnswer(call -> withId(call.getArgument(0), 5L));
    when(routeRepository.findWithGradeById(5L))
        .thenReturn(Optional.of(withId(new Route(Discipline.LEAD, HoldColour.RED, lead6a), 5L)));
    UUID key = UUID.randomUUID();

    CreateResult<Route> result = routeService.create("admin", key, Discipline.LEAD, HoldColour.RED, LEAD_6A);

    assertThat(result.status()).isEqualTo(201);
    assertThat(result.resource().getGrade()).isSameAs(lead6a);
    verify(idempotencyService).execute(eq("admin"), eq(key), eq(IdempotentResource.ROUTE),
        eq("discipline=LEAD|holdColour=RED|gradeId=13"), any());
  }

  @Test void createWithGradeOfOtherDisciplineFails()
  {
    givenGrades();
    givenIdempotencyServiceRunsCreate();

    assertThatThrownBy(() -> routeService.create("admin", UUID.randomUUID(), Discipline.LEAD, HoldColour.RED,
        BOULDER_GREEN)).isInstanceOf(InvalidGradeException.class);
    verify(routeRepository, never()).save(any());
  }

  @Test void createWithUnknownGradeFails()
  {
    givenGrades();
    givenIdempotencyServiceRunsCreate();

    assertThatThrownBy(() -> routeService.create("admin", UUID.randomUUID(), Discipline.LEAD, HoldColour.RED, 999L))
        .isInstanceOf(InvalidGradeException.class);
    verify(routeRepository, never()).save(any());
  }

  // --- update ---

  @Test void updateChangesAllFieldsIncludingDisciplineAndGrade()
  {
    givenGrades();
    Route route = givenRoute(new Route(Discipline.LEAD, HoldColour.RED, lead6a));

    routeService.update(route.getId(), Discipline.BOULDER, HoldColour.TEAL, BOULDER_GREEN);

    assertThat(route.getDiscipline()).isEqualTo(Discipline.BOULDER);
    assertThat(route.getHoldColour()).isEqualTo(HoldColour.TEAL);
    assertThat(route.getGrade()).isSameAs(boulderGreen);
  }

  @Test void updateWithGradeOfOtherDisciplineFails()
  {
    givenGrades();
    Route route = givenRoute(new Route(Discipline.LEAD, HoldColour.RED, lead6a));

    assertThatThrownBy(() -> routeService.update(route.getId(), Discipline.LEAD, HoldColour.RED, BOULDER_GREEN))
        .isInstanceOf(InvalidGradeException.class);
    assertThat(route.getGrade()).isSameAs(lead6a);
  }

  @Test void updateArchivedRouteFailsBeforeCheckingTheGrade()
  {
    givenGrades();
    Route route = givenRoute(new Route(Discipline.LEAD, HoldColour.RED, lead6a));
    route.archive();

    assertThatThrownBy(() -> routeService.update(route.getId(), Discipline.LEAD, HoldColour.RED, BOULDER_GREEN))
        .isInstanceOf(RouteArchivedException.class);
  }

  @Test void updateUnknownRouteFails()
  {
    when(routeRepository.findWithGradeById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> routeService.update(99L, Discipline.LEAD, HoldColour.RED, LEAD_6A))
        .isInstanceOf(RouteNotFoundException.class);
  }

  // --- archive ---

  @Test void archiveIsIdempotent()
  {
    Route route = givenRoute(new Route(Discipline.LEAD, HoldColour.RED, lead6a));

    routeService.archive(route.getId());
    routeService.archive(route.getId());

    assertThat(route.isArchived()).isTrue();
  }

  // --- findActive ---

  @Test void findActiveWithGradeOfOtherDisciplineFails()
  {
    givenGrades();

    assertThatThrownBy(() -> routeService.findActive(Discipline.LEAD, BOULDER_GREEN, null))
        .isInstanceOf(InvalidGradeException.class);
    verify(routeRepository, never()).findActive(any(), any(), any());
  }

  @Test void findActiveWithUnknownGradeFails()
  {
    givenGrades();

    assertThatThrownBy(() -> routeService.findActive(null, 999L, null)).isInstanceOf(InvalidGradeException.class);
  }

  @Test void findActiveWithGradeButNoDisciplineIsAllowed()
  {
    givenGrades();
    when(routeRepository.findActive(null, BOULDER_GREEN, null)).thenReturn(List.of());

    assertThat(routeService.findActive(null, BOULDER_GREEN, null)).isEmpty();
  }

  // --- helpers ---

  private void givenGrades()
  {
    when(gradeRepository.findById(LEAD_6A)).thenReturn(Optional.of(lead6a));
    when(gradeRepository.findById(BOULDER_GREEN)).thenReturn(Optional.of(boulderGreen));
    when(gradeRepository.findById(999L)).thenReturn(Optional.empty());
  }

  private void givenIdempotencyServiceRunsCreate()
  {
    when(idempotencyService.execute(any(), any(), any(), any(), any())).thenAnswer(call -> {
      Supplier<Long> create = call.getArgument(4);
      return new IdempotentResult(create.get(), 201, false);
    });
  }

  private Route givenRoute(Route route)
  {
    withId(route, 5L);
    when(routeRepository.findWithGradeById(5L)).thenReturn(Optional.of(route));
    return route;
  }

  // Grade is read-only reference data with a protected constructor, so the unit test fills it via reflection.
  private static Grade grade(Long id, Discipline discipline, String label)
  {
    Grade grade = BeanUtils.instantiateClass(Grade.class);
    ReflectionTestUtils.setField(grade, "id", id);
    ReflectionTestUtils.setField(grade, "discipline", discipline);
    ReflectionTestUtils.setField(grade, "label", label);
    return grade;
  }

  private static Route withId(Route route, Long id)
  {
    ReflectionTestUtils.setField(route, "id", id);
    return route;
  }

}
