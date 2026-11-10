package dk.horelican.climbing.service;

public class RouteHasAttemptsException extends RuntimeException
{

  public RouteHasAttemptsException()
  {
    super("This route already has attempts, so its discipline can't be changed.");
  }

}
