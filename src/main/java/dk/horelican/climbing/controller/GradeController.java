package dk.horelican.climbing.controller;

import dk.horelican.climbing.dto.GradeResponse;
import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.service.GradeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController @RequestMapping("/api/v1/grades") public class GradeController
{

  private final GradeService gradeService;

  public GradeController(GradeService gradeService)
  {
    this.gradeService = gradeService;
  }

  // A missing or unknown discipline is rejected with 400 by Spring MVC before this method runs.
  @GetMapping public List<GradeResponse> findByDiscipline(@RequestParam Discipline discipline)
  {
    return gradeService.findByDiscipline(discipline).stream().map(this::toResponse).toList();
  }

  private GradeResponse toResponse(Grade grade)
  {
    return new GradeResponse(grade.getId(), grade.getLabel(), grade.getRank());
  }

}
