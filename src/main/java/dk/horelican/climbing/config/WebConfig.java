package dk.horelican.climbing.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration public class WebConfig implements WebMvcConfigurer
{

  @Override public void addViewControllers(ViewControllerRegistry registry)
  {
    registry.addViewController("/login").setViewName("forward:/login.html");
    registry.addViewController("/admin").setViewName("forward:/admin.html");
    // The route page reads the route id from the URL (/routes/42) in route.js.
    registry.addViewController("/routes/{id}").setViewName("forward:/route.html");
    registry.addViewController("/history").setViewName("forward:/history.html");
    registry.addViewController("/pyramid").setViewName("forward:/pyramid.html");
  }

}
