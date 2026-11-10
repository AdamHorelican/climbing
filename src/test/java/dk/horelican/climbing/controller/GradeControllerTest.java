package dk.horelican.climbing.controller;

import dk.horelican.climbing.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Logged in as the real test admin from the database (not a mock user), so ActiveUserFilter accepts the session.
@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc @WithUserDetails("test-admin")
class GradeControllerTest
{

  private static final List<String> LEAD_LABELS = List.of("4a", "4a+", "4b", "4b+", "4c", "4c+", "5a", "5a+", "5b",
      "5b+", "5c", "5c+", "6a", "6a+", "6b", "6b+", "6c", "6c+", "7a", "7a+", "7b", "7b+", "7c", "7c+", "8a", "8a+",
      "8b");
  private static final List<Integer> LEAD_RANKS = List.of(40, 50, 60, 70, 80, 90, 100, 110, 120, 130, 140, 150, 160,
      170, 180, 190, 200, 210, 220, 230, 240, 250, 260, 270, 280, 290, 300);

  @Autowired MockMvc mockMvc;

  @Test void leadReturnsAll27GradesOrderedByRank() throws Exception
  {
    mockMvc.perform(get("/api/v1/grades").param("discipline", "LEAD"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(27)))
        .andExpect(jsonPath("$[0].label").value("4a"))
        .andExpect(jsonPath("$[26].label").value("8b"))
        .andExpect(jsonPath("$[*].label", contains(LEAD_LABELS.toArray())))
        .andExpect(jsonPath("$[*].rank", contains(LEAD_RANKS.toArray())))
        .andExpect(jsonPath("$[0].id").isNumber())
        .andExpect(jsonPath("$[0].discipline").doesNotExist());
  }

  @Test void boulderReturns6GradesGreenToBlack() throws Exception
  {
    mockMvc.perform(get("/api/v1/grades").param("discipline", "BOULDER"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(6)))
        .andExpect(jsonPath("$[0].label").value("green"))
        .andExpect(jsonPath("$[5].label").value("black"))
        .andExpect(jsonPath("$[*].label", contains("green", "yellow", "blue", "purple", "red", "black")))
        .andExpect(jsonPath("$[*].rank", contains(10, 20, 30, 40, 50, 60)));
  }

  @Test void missingDisciplineReturns400() throws Exception
  {
    mockMvc.perform(get("/api/v1/grades")).andExpect(status().isBadRequest());
  }

  @Test void unknownDisciplineReturns400() throws Exception
  {
    mockMvc.perform(get("/api/v1/grades").param("discipline", "SKIING")).andExpect(status().isBadRequest());
  }

  @Test @WithAnonymousUser void withoutLoginReturns401() throws Exception
  {
    mockMvc.perform(get("/api/v1/grades").param("discipline", "LEAD")).andExpect(status().isUnauthorized());
  }

}
