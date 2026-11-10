package dk.horelican.climbing.service;

public class DuplicateRouteException extends RuntimeException
{

  public DuplicateRouteException()
  {
    super("An identical active route already exists");
  }

}
