package dk.horelican.climbing;

import org.springframework.boot.SpringApplication;

public class TestClimbingApplication
{

  public static void main(String[] args)
  {
    SpringApplication.from(ClimbingApplication::main)
        .with(TestcontainersConfiguration.class).run(args);
  }

}
