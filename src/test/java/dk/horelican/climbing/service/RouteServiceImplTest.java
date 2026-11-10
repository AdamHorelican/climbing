package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.model.RouteStatus;
import dk.horelican.climbing.repository.AttemptRepository;
import dk.horelican.climbing.repository.GradeRepository;
import dk.horelican.climbing.repository.RouteProgress;
import dk.horelican.climbing.repository.RouteRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RouteServiceImplTest
{

  private static final Long LEAD_6A = 13L;
  private static final Long BOULDER_GREEN = 28L;

  private final RouteRepository routeRepository = mock(RouteRepository.class);
  private final GradeRepository gradeRepository = mock(GradeRepository.class);
  private final IdempotencyService idempotencyService = mock(IdempotencyService.class);
  private final AttemptRepository attemptRepository = mock(AttemptRepository.class);
  private final UserService userService = mock(UserService.class);
  private final RouteServiceImpl routeService = new RouteServiceImpl(routeRepository, gradeRepository,
      attemptRepository, idempotencyService, userService);

  private final Grade lead6a = grade(LEAD_6A, Discipline.LEAD, "6a");
  private final Grade boulderGreen = grade(BOULDER_GREEN, Discipline.BOULDER, "green");

  // --- create ---

  @Test void createSavesRouteWithMatchingGradeUnderRouteFingerprint()
  {
    givenGrades();
    givenIdempotencyServiceRunsCreate();
    when(routeRepository.saveAndFlush(any(Route.class))).thenAnswer(call -> withId(call.getArgument(0), 5L));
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
    verify(routeRepository, never()).saveAndFlush(any());
  }

  @Test void createWithUnknownGradeFails()
  {
    givenGrades();
    givenIdempotencyServiceRunsCreate();

    assertThatThrownBy(() -> routeService.create("admin", UUID.randomUUID(), Discipline.LEAD, HoldColour.RED, 999L))
        .isInstanceOf(InvalidGradeException.class);
    verify(routeRepository, never()).saveAndFlush(any());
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

  // --- discipline is fixed once a route has attempts ---

  @Test void changingDisciplineOfRouteWithAttemptsFails()
  {
    givenGrades();
    Route route = givenRoute(new Route(Discipline.LEAD, HoldColour.RED, lead6a));
    when(attemptRepository.existsByRouteId(route.getId())).thenReturn(true);

    assertThatThrownBy(() -> routeService.update(route.getId(), Discipline.BOULDER, HoldColour.RED, BOULDER_GREEN))
        .isInstanceOf(RouteHasAttemptsException.class);
    assertThat(route.getDiscipline()).isEqualTo(Discipline.LEAD);
  }

  @Test void routeWithAttemptsCanStillChangeColourAndGrade()
  {
    Grade lead6b = grade(14L, Discipline.LEAD, "6b");
    givenGrades();
    when(gradeRepository.findById(14L)).thenReturn(Optional.of(lead6b));
    Route route = givenRoute(new Route(Discipline.LEAD, HoldColour.RED, lead6a));
    when(attemptRepository.existsByRouteId(route.getId())).thenReturn(true);

    routeService.update(route.getId(), Discipline.LEAD, HoldColour.BLUE, 14L);

    assertThat(route.getHoldColour()).isEqualTo(HoldColour.BLUE);
    assertThat(route.getGrade()).isSameAs(lead6b);
  }

  // --- no two identical active routes ---

  @Test void createIdenticalToActiveRouteFails()
  {
    givenGrades();
    givenIdempotencyServiceRunsCreate();
    when(routeRepository.existsActiveIdentical(Discipline.LEAD, HoldColour.RED, LEAD_6A, null)).thenReturn(true);

    assertThatThrownBy(() -> routeService.create("admin", UUID.randomUUID(), Discipline.LEAD, HoldColour.RED,
        LEAD_6A)).isInstanceOf(DuplicateRouteException.class).hasMessage("An identical active route already exists");
    verify(routeRepository, never()).saveAndFlush(any());
  }

  @Test void updateChecksDuplicatesExcludingTheRouteItself()
  {
    givenGrades();
    Route route = givenRoute(new Route(Discipline.LEAD, HoldColour.RED, lead6a));
    when(routeRepository.existsActiveIdentical(Discipline.LEAD, HoldColour.BLUE, LEAD_6A, route.getId()))
        .thenReturn(true);

    assertThatThrownBy(() -> routeService.update(route.getId(), Discipline.LEAD, HoldColour.BLUE, LEAD_6A))
        .isInstanceOf(DuplicateRouteException.class);
    assertThat(route.getHoldColour()).isEqualTo(HoldColour.RED);
  }

  @Test void uniqueIndexViolationFromTheDatabaseBecomesDuplicateRoute()
  {
    // The service check passed (a parallel request inserted the same route a moment later), but the index fires.
    givenGrades();
    givenIdempotencyServiceRunsCreate();
    when(routeRepository.saveAndFlush(any(Route.class))).thenThrow(violation("uq_route_active_identity"));

    assertThatThrownBy(() -> routeService.create("admin", UUID.randomUUID(), Discipline.LEAD, HoldColour.RED,
        LEAD_6A)).isInstanceOf(DuplicateRouteException.class);
  }

  @Test void otherDatabaseViolationsAreNotReportedAsDuplicates()
  {
    givenGrades();
    givenIdempotencyServiceRunsCreate();
    when(routeRepository.saveAndFlush(any(Route.class))).thenThrow(violation("fk_route_grade_discipline"));

    assertThatThrownBy(() -> routeService.create("admin", UUID.randomUUID(), Discipline.LEAD, HoldColour.RED,
        LEAD_6A)).isInstanceOf(DataIntegrityViolationException.class);
  }

  // Shaped like what Spring + Hibernate throw for a PostgreSQL constraint violation.
  private static DataIntegrityViolationException violation(String constraintName)
  {
    return new DataIntegrityViolationException("could not execute statement",
        new ConstraintViolationException("duplicate key", new SQLException("23505"), constraintName));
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

    assertThatThrownBy(() -> routeService.findActive("anna", Discipline.LEAD, BOULDER_GREEN, null, null))
        .isInstanceOf(InvalidGradeException.class);
    verify(routeRepository, never()).findActive(any(), any(), any());
  }

  @Test void findActiveWithUnknownGradeFails()
  {
    givenGrades();

    assertThatThrownBy(() -> routeService.findActive("anna", null, 999L, null, null))
        .isInstanceOf(InvalidGradeException.class);
  }

  @Test void findActiveWithGradeButNoDisciplineIsAllowed()
  {
    givenGrades();
    givenAnna();
    when(routeRepository.findActive(null, BOULDER_GREEN, null)).thenReturn(List.of());

    assertThat(routeService.findActive("anna", null, BOULDER_GREEN, null, null)).isEmpty();
  }

  // --- my status on each route ---

  @Test void noProgressRowMeansNotTried()
  {
    assertThat(RouteServiceImpl.statusOf(null)).isEqualTo(RouteStatus.NOT_TRIED);
  }

  @Test void progressWithoutSuccessMeansTried()
  {
    assertThat(RouteServiceImpl.statusOf(0)).isEqualTo(RouteStatus.TRIED);
  }

  @Test void progressWithSuccessMeansFinished()
  {
    assertThat(RouteServiceImpl.statusOf(1)).isEqualTo(RouteStatus.FINISHED);
  }

  @Test void findActiveGivesEveryRouteItsStatusFromTheCurrentUsersProgress()
  {
    givenAnna();
    Route notTried = withId(new Route(Discipline.LEAD, HoldColour.RED, lead6a), 1L);
    Route tried = withId(new Route(Discipline.LEAD, HoldColour.BLUE, lead6a), 2L);
    Route finished = withId(new Route(Discipline.BOULDER, HoldColour.RED, boulderGreen), 3L);
    when(routeRepository.findActive(null, null, null)).thenReturn(List.of(notTried, tried, finished));
    when(attemptRepository.findProgressByUserId(ANNA)).thenReturn(List.of(progress(2L, 0), progress(3L, 1)));

    assertThat(routeService.findActive("anna", null, null, null, null)).containsExactly(
        new RouteWithStatus(notTried, RouteStatus.NOT_TRIED),
        new RouteWithStatus(tried, RouteStatus.TRIED),
        new RouteWithStatus(finished, RouteStatus.FINISHED));
  }

  @Test void findActiveKeepsOnlyRoutesWithTheRequestedStatus()
  {
    givenAnna();
    Route notTried = withId(new Route(Discipline.LEAD, HoldColour.RED, lead6a), 1L);
    Route tried = withId(new Route(Discipline.LEAD, HoldColour.BLUE, lead6a), 2L);
    when(routeRepository.findActive(null, null, null)).thenReturn(List.of(notTried, tried));
    when(attemptRepository.findProgressByUserId(ANNA)).thenReturn(List.of(progress(2L, 0)));

    assertThat(routeService.findActive("anna", null, null, null, RouteStatus.NOT_TRIED))
        .containsExactly(new RouteWithStatus(notTried, RouteStatus.NOT_TRIED));
  }

  @Test void statusesOfManyRoutesComeFromOneProgressQuery()
  {
    givenAnna();
    List<Route> routes = IntStream.rangeClosed(1, 30)
        .mapToObj(id -> withId(new Route(Discipline.LEAD, HoldColour.RED, lead6a), (long) id))
        .toList();
    when(routeRepository.findActive(null, null, null)).thenReturn(routes);
    when(attemptRepository.findProgressByUserId(ANNA)).thenReturn(List.of());

    assertThat(routeService.findActive("anna", null, null, null, null)).hasSize(30);
    verify(attemptRepository, times(1)).findProgressByUserId(ANNA);
  }

  // --- helpers ---

  private static final Long ANNA = 1L;

  private void givenAnna()
  {
    AppUser anna = new AppUser("anna", "hash", Role.MEMBER);
    ReflectionTestUtils.setField(anna, "id", ANNA);
    when(userService.findByUsername("anna")).thenReturn(anna);
  }

  private static RouteProgress progress(Long routeId, Integer finished)
  {
    return new RouteProgress()
    {
      @Override public Long getRouteId()
      {
        return routeId;
      }

      @Override public Integer getFinished()
      {
        return finished;
      }
    };
  }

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
