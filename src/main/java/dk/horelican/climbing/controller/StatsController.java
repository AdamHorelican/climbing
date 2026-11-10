package dk.horelican.climbing.controller;

import dk.horelican.climbing.dto.GradeResponse;
import dk.horelican.climbing.dto.PyramidRowResponse;
import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.repository.GradeCount;
import dk.horelican.climbing.service.StatsService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Any logged-in user, always on their own attempts only. */
@RestController @RequestMapping("/api/v1/stats") public class StatsController
{

  private final StatsService statsService;

  public StatsController(StatsService statsService)
  {
    this.statsService = statsService;
  }

  // A missing or unknown discipline is rejected with 400 by Spring MVC before this method runs.
  @GetMapping("/pyramid") public List<PyramidRowResponse> pyramid(@RequestParam Discipline discipline,
      Authentication authentication)
  {
    return statsService.pyramid(authentication.getName(), discipline).stream().map(this::toResponse).toList();
  }

  private PyramidRowResponse toResponse(GradeCount row)
  {
    return new PyramidRowResponse(toResponse(row.grade()), row.count());
  }

  private GradeResponse toResponse(Grade grade)
  {
    return new GradeResponse(grade.getId(), grade.getLabel(), grade.getRank());
  }

}
