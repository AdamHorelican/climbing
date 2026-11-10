package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.repository.GradeRepository;
import dk.horelican.climbing.repository.RouteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service public class RouteServiceImpl implements RouteService
{

  private final RouteRepository routeRepository;
  private final GradeRepository gradeRepository;
  private final IdempotencyService idempotencyService;

  public RouteServiceImpl(RouteRepository routeRepository, GradeRepository gradeRepository,
      IdempotencyService idempotencyService)
  {
    this.routeRepository = routeRepository;
    this.gradeRepository = gradeRepository;
    this.idempotencyService = idempotencyService;
  }

  @Override @Transactional(readOnly = true) public List<Route> findActive(Discipline discipline, Long gradeId,
      HoldColour holdColour)
  {
    if (gradeId != null)
    {
      Grade grade = gradeRepository.findById(gradeId).orElseThrow(() -> new InvalidGradeException("Unknown grade."));
      if (discipline != null && grade.getDiscipline() != discipline)
      {
        throw new InvalidGradeException("This grade does not belong to the selected discipline.");
      }
    }
    return routeRepository.findActive(discipline, gradeId, holdColour);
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
          return routeRepository.save(new Route(discipline, holdColour, grade)).getId();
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
    route.update(discipline, holdColour, gradeFor(discipline, gradeId));
    return route;
  }

  @Override @Transactional public void archive(Long id)
  {
    findById(id).archive();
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
