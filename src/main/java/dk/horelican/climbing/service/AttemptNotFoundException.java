package dk.horelican.climbing.service;

public class AttemptNotFoundException extends RuntimeException
{

  public AttemptNotFoundException()
  {
    super("No attempt with this id.");
  }

}
