package dk.horelican.climbing.service;

public class UsernameTakenException extends RuntimeException
{

  public UsernameTakenException()
  {
    super("This username is already taken.");
  }

}
