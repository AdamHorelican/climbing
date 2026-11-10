package dk.horelican.climbing.service;

public class RouteArchivedException extends RuntimeException
{

  public RouteArchivedException()
  {
    super("This route is archived and can no longer be changed.");
  }

  public RouteArchivedException(String message)
  {
    super(message);
  }

}
