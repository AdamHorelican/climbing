package dk.horelican.climbing.service;

/** The answers don't fit the route's discipline or contradict each other (e.g. CLEAN with breaks). */
public class InvalidAttemptException extends RuntimeException
{

  public InvalidAttemptException(String message)
  {
    super(message);
  }

}
