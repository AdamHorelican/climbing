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
  }

}
