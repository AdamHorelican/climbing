package dk.horelican.climbing.service;

public class UserNotFoundException extends RuntimeException
{

  public UserNotFoundException()
  {
    super("No user with this id.");
  }

}
