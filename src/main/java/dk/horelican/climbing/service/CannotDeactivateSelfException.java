package dk.horelican.climbing.service;

public class CannotDeactivateSelfException extends RuntimeException
{

  public CannotDeactivateSelfException()
  {
    super("You cannot deactivate your own account.");
  }

}
