package dk.horelican.climbing.controller;

import dk.horelican.climbing.dto.HealthResponse;
import dk.horelican.climbing.service.HealthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Separate class from HealthControllerTest: the mocked service would otherwise replace the real one there too.
@WebMvcTest(HealthController.class) class HealthControllerDownTest
{

  @Autowired MockMvc mockMvc;

  @MockitoBean HealthService healthService;

  @Test void healthReturns503WhenDatabaseIsDown() throws Exception
  {
    when(healthService.check()).thenReturn(new HealthResponse("DOWN", "DOWN"));

    mockMvc.perform(get("/api/v1/health"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(content().json("{\"status\":\"DOWN\",\"database\":\"DOWN\"}", JsonCompareMode.STRICT));
  }

}
