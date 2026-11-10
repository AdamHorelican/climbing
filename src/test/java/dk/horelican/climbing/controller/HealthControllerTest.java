package dk.horelican.climbing.controller;

import dk.horelican.climbing.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc class HealthControllerTest
{

  @Autowired MockMvc mockMvc;

  @Test void healthReturnsUpWhenDatabaseIsReachable() throws Exception
  {
    mockMvc.perform(get("/api/v1/health"))
        .andExpect(status().isOk())
        .andExpect(content().json("{\"status\":\"UP\",\"database\":\"UP\"}", JsonCompareMode.STRICT));
  }

}
