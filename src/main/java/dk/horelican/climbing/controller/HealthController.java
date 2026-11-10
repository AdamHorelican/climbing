package dk.horelican.climbing.controller;

import dk.horelican.climbing.dto.HealthResponse;
import dk.horelican.climbing.service.HealthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController @RequestMapping("/api/v1/health") public class HealthController
{

  private final HealthService healthService;

  public HealthController(HealthService healthService)
  {
    this.healthService = healthService;
  }

  @GetMapping public ResponseEntity<HealthResponse> health()
  {
    HealthResponse response = healthService.check();
    HttpStatus status = "UP".equals(response.database()) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
    return ResponseEntity.status(status).body(response);
  }

}
