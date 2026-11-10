package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.model.RouteStatus;
import dk.horelican.climbing.repository.AttemptRepository;
import dk.horelican.climbing.repository.GradeRepository;
import dk.horelican.climbing.repository.RouteProgress;
import dk.horelican.climbing.repository.RouteRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Service public class RouteServiceImpl implements RouteService
{

  /** Partial unique index from V7: one active route per (discipline, hold_colour, grade_id). */
  static final String ACTIVE_ROUTE_INDEX = "uq_route_active_identity";

  private final RouteRepository routeRepository;
  private final GradeRepository gradeRepository;
  private final AttemptRepository attemptRepository;
  private final IdempotencyService idempotencyService;
  private final UserService userService;

  public RouteServiceImpl(RouteRepository routeRepository, GradeRepository gradeRepository,
      AttemptRepository attemptRepository, IdempotencyService idempotencyService, UserService userService)
  {
    this.routeRepository = routeRepository;
    this.gradeRepository = gradeRepository;
    this.attemptRepository = attemptRepository;
    this.idempotencyService = idempotencyService;
    this.userService = userService;
  }

  @Override @Transactional(readOnly = true) public List<RouteWithStatus> findActive(String username,
      Discipline discipline, Long gradeId, HoldColour holdColour, RouteStatus myStatus)
  {
    if (gradeId != null)
    {
      Grade grade = gradeRepository.findById(gradeId).orElseThrow(() -> new InvalidGradeException("Unknown grade."));
      if (discipline != null && grade.getDiscipline() != discipline)
      {
        throw new InvalidGradeException("This grade does not belong to the selected discipline.");
      }
    }
    List<Route> routes = routeRepository.findActive(discipline, gradeId, holdColour);
    // ONE query for the statuses of all routes (scoped to this user), never one query per route.
    Long userId = userService.findByUsername(username).getId();
    Map<Long, Integer> finishedByRouteId = attemptRepository.findProgressByUserId(userId).stream()
        .collect(Collectors.toMap(RouteProgress::getRouteId, RouteProgress::getFinished));
    // The list is not paginated, so filtering by status here is simple and returns the same as doing it in SQL.
    return routes.stream()
        .map(route -> new RouteWithStatus(route, statusOf(finishedByRouteId.get(route.getId()))))
        .filter(item -> myStatus == null || item.myStatus() == myStatus)
        .toList();
  }

  /** null: no attempts on the route; 1: at least one successful attempt; 0: attempts, none successful. */
  static RouteStatus statusOf(Integer finished)
  {
    if (finished == null)
    {
      return RouteStatus.NOT_TRIED;
    }
    return finished == 1 ? RouteStatus.FINISHED : RouteStatus.TRIED;
  }

  @Override @Transactional(readOnly = true) public Route findById(Long id)
  {
    return routeRepository.findWithGradeById(id).orElseThrow(RouteNotFoundException::new);
  }

  @Override @Transactional public CreateResult<Route> create(String adminUsername, UUID idempotencyKey,
      Discipline discipline, HoldColour holdColour, Long gradeId)
  {
    String fingerprint = "discipline=" + discipline + "|holdColour=" + holdColour + "|gradeId=" + gradeId;
    IdempotentResult result = idempotencyService.execute(adminUsername, idempotencyKey, IdempotentResource.ROUTE,
        fingerprint, () -> {
          Grade grade = gradeFor(discipline, gradeId);
          requireNoActiveIdentical(discipline, holdColour, gradeId, null);
          return flushOrDuplicate(() -> routeRepository.saveAndFlush(new Route(discipline, holdColour, grade)))
              .getId();
        });
    return new CreateResult<>(findById(result.resourceId()), result.status(), result.replayed());
  }

  @Override @Transactional public Route update(Long id, Discipline discipline, HoldColour holdColour, Long gradeId)
  {
    Route route = findById(id);
    if (route.isArchived())
    {
      throw new RouteArchivedException();
    }
    // Attempts store the route's discipline and its answers depend on it (and the database ties them together), so
    // a route that has been attempted keeps its discipline. Colour and grade can still change.
    if (route.getDiscipline() != discipline && attemptRepository.existsByRouteId(id))
    {
      throw new RouteHasAttemptsException();
    }
    Grade grade = gradeFor(discipline, gradeId);
    requireNoActiveIdentical(discipline, holdColour, gradeId, id);
    route.update(discipline, holdColour, grade);
    return flushOrDuplicate(() -> {
      routeRepository.flush();
      return route;
    });
  }

  @Override @Transactional public void archive(Long id)
  {
    findById(id).archive();
  }

  // Archived routes don't count, and an edited route is not its own duplicate.
  private void requireNoActiveIdentical(Discipline discipline, HoldColour holdColour, Long gradeId, Long routeId)
  {
    if (routeRepository.existsActiveIdentical(discipline, holdColour, gradeId, routeId))
    {
      throw new DuplicateRouteException();
    }
  }

  // The check above gives the normal 409. If two requests pass it at the same moment (e.g. an edit and a create),
  // the partial unique index rejects the second write; that is reported as the same 409 instead of a 500.
  // Flushing here makes the database answer inside this method, where it can still be translated.
  private static Route flushOrDuplicate(Supplier<Route> write)
  {
    try
    {
      return write.get();
    }
    catch (DataIntegrityViolationException e)
    {
      if (violates(e, ACTIVE_ROUTE_INDEX))
      {
        throw new DuplicateRouteException();
      }
      throw e;
    }
  }

  private static boolean violates(DataIntegrityViolationException e, String constraintName)
  {
    for (Throwable cause = e; cause != null; cause = cause.getCause())
    {
      if (cause instanceof ConstraintViolationException violation
          && constraintName.equalsIgnoreCase(violation.getConstraintName()))
      {
        return true;
      }
    }
    return false;
  }

  // The service rule (-> 400 with a clear message); the composite foreign key in the database is the safety net.
  private Grade gradeFor(Discipline discipline, Long gradeId)
  {
    Grade grade = gradeRepository.findById(gradeId).orElseThrow(() -> new InvalidGradeException("Unknown grade."));
    if (grade.getDiscipline() != discipline)
    {
      throw new InvalidGradeException("This grade does not belong to the route's discipline.");
    }
    return grade;
  }

}
