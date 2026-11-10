package dk.horelican.climbing.controller;

import dk.horelican.climbing.dto.GradeResponse;
import dk.horelican.climbing.dto.RouteRequest;
import dk.horelican.climbing.dto.RouteResponse;
import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.model.RouteStatus;
import dk.horelican.climbing.service.CreateResult;
import dk.horelican.climbing.service.RouteService;
import dk.horelican.climbing.service.RouteWithStatus;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Reading is open to every logged-in user; creating, editing and archiving are ADMIN only (see SecurityConfig). */
@RestController @RequestMapping("/api/v1/routes") public class RouteController
{

  private final RouteService routeService;

  public RouteController(RouteService routeService)
  {
    this.routeService = routeService;
  }

  // An invalid discipline, holdColour or myStatus value is rejected with 400 by Spring MVC before this method runs.
  @GetMapping public List<RouteResponse> findActive(@RequestParam(required = false) Discipline discipline,
      @RequestParam(required = false) Long gradeId, @RequestParam(required = false) HoldColour holdColour,
      @RequestParam(required = false) RouteStatus myStatus, Authentication authentication)
  {
    return routeService.findActive(authentication.getName(), discipline, gradeId, holdColour, myStatus).stream()
        .map(this::toResponse)
        .toList();
  }

  @GetMapping("/{id}") public RouteResponse findById(@PathVariable Long id)
  {
    return toResponse(routeService.findById(id));
  }

  @PostMapping public ResponseEntity<RouteResponse> create(@RequestHeader("Idempotency-Key") UUID idempotencyKey,
      @Valid @RequestBody RouteRequest request, Authentication authentication)
  {
    CreateResult<Route> result = routeService.create(authentication.getName(), idempotencyKey, request.discipline(),
        request.holdColour(), request.gradeId());
    Route route = result.resource();
    return ResponseEntity.status(result.status())
        .location(URI.create("/api/v1/routes/" + route.getId()))
        .body(toResponse(route));
  }

  @PutMapping("/{id}") public RouteResponse update(@PathVariable Long id, @Valid @RequestBody RouteRequest request)
  {
    return toResponse(routeService.update(id, request.discipline(), request.holdColour(), request.gradeId()));
  }

  @PostMapping("/{id}/archive") public ResponseEntity<Void> archive(@PathVariable Long id)
  {
    routeService.archive(id);
    return ResponseEntity.noContent().build();
  }

  private RouteResponse toResponse(RouteWithStatus item)
  {
    return toResponse(item.route(), item.myStatus());
  }

  private RouteResponse toResponse(Route route)
  {
    return toResponse(route, null);
  }

  private RouteResponse toResponse(Route route, RouteStatus myStatus)
  {
    return new RouteResponse(route.getId(), route.getDiscipline(), route.getHoldColour(), toResponse(route.getGrade()),
        route.getCreatedAt(), route.isArchived(), myStatus);
  }

  private GradeResponse toResponse(Grade grade)
  {
    return new GradeResponse(grade.getId(), grade.getLabel(), grade.getRank());
  }

}
