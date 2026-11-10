package dk.horelican.climbing.service;

public class RouteNotFoundException extends RuntimeException
{

  public RouteNotFoundException()
  {
    super("No route with this id.");
  }

}
