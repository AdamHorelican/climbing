package dk.horelican.climbing.controller;

import dk.horelican.climbing.dto.AttemptRequest;
import dk.horelican.climbing.dto.AttemptResponse;
import dk.horelican.climbing.dto.GradeResponse;
import dk.horelican.climbing.model.Attempt;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.service.AttemptAnswers;
import dk.horelican.climbing.service.AttemptService;
import dk.horelican.climbing.service.CreateResult;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Any logged-in user, always on their own attempts only (the service scopes every query to the current user). */
@RestController public class AttemptController
{

  private final AttemptService attemptService;

  public AttemptController(AttemptService attemptService)
  {
    this.attemptService = attemptService;
  }

  @PostMapping("/api/v1/routes/{routeId}/attempts") public ResponseEntity<AttemptResponse> create(
      @PathVariable Long routeId, @RequestHeader("Idempotency-Key") UUID idempotencyKey,
      @Valid @RequestBody AttemptRequest request, Authentication authentication)
  {
    CreateResult<Attempt> result = attemptService.create(authentication.getName(), idempotencyKey, routeId,
        toAnswers(request));
    Attempt attempt = result.resource();
    return ResponseEntity.status(result.status())
        .location(URI.create("/api/v1/attempts/" + attempt.getId()))
        .body(toResponse(attempt));
  }

  @GetMapping("/api/v1/routes/{routeId}/attempts") public List<AttemptResponse> historyOnRoute(
      @PathVariable Long routeId, Authentication authentication)
  {
    return attemptService.historyOnRoute(authentication.getName(), routeId).stream().map(this::toResponse).toList();
  }

  @GetMapping("/api/v1/attempts/{id}") public AttemptResponse findOwn(@PathVariable Long id,
      Authentication authentication)
  {
    return toResponse(attemptService.findOwn(authentication.getName(), id));
  }

  @PutMapping("/api/v1/attempts/{id}") public AttemptResponse update(@PathVariable Long id,
      @Valid @RequestBody AttemptRequest request, Authentication authentication)
  {
    return toResponse(attemptService.update(authentication.getName(), id, toAnswers(request)));
  }

  @DeleteMapping("/api/v1/attempts/{id}") public ResponseEntity<Void> delete(@PathVariable Long id,
      Authentication authentication)
  {
    attemptService.delete(authentication.getName(), id);
    return ResponseEntity.noContent().build();
  }

  private AttemptAnswers toAnswers(AttemptRequest request)
  {
    return new AttemptAnswers(request.leadOutcome(), request.breaks(), request.limiter(), request.boulderFinished(),
        request.tries(), request.feltDifficulty(), request.note());
  }

  private AttemptResponse toResponse(Attempt attempt)
  {
    return new AttemptResponse(attempt.getId(), attempt.getRoute().getId(), attempt.getDiscipline(),
        toResponse(attempt.getGrade()), attempt.getAttemptedAt(), attempt.getLeadOutcome(), attempt.getBreaks(),
        attempt.getLimiter(), attempt.getBoulderFinished(), attempt.getTries(), attempt.getFeltDifficulty(),
        attempt.getNote());
  }

  private GradeResponse toResponse(Grade grade)
  {
    return new GradeResponse(grade.getId(), grade.getLabel(), grade.getRank());
  }

}
