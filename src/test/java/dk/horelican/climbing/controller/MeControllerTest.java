package dk.horelican.climbing.controller;

import dk.horelican.climbing.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class) @SpringBootTest @AutoConfigureMockMvc class MeControllerTest
{

  @Autowired MockMvc mockMvc;
  @Autowired UserDetailsService userDetailsService;

  @Test void returnsUsernameAndRoleOfTheLoggedInUser() throws Exception
  {
    mockMvc.perform(get("/api/v1/me").with(user(userDetailsService.loadUserByUsername("test-admin"))))
        .andExpect(status().isOk())
        .andExpect(content().json("{\"username\":\"test-admin\",\"role\":\"ADMIN\"}", JsonCompareMode.STRICT));
  }

  @Test void withoutLoginReturns401ProblemDetails() throws Exception
  {
    mockMvc.perform(get("/api/v1/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(401));
  }

}
