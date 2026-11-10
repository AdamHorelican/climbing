package dk.horelican.climbing.service;

/** The grade does not exist, or belongs to another discipline (e.g. a lead route with grade "green"). */
public class InvalidGradeException extends RuntimeException
{

  public InvalidGradeException(String message)
  {
    super(message);
  }

}
