package dk.horelican.climbing.service;

/** The history cursor is not one this server produced (or it was changed). Mapped to 400. */
public class InvalidCursorException extends RuntimeException
{

  public InvalidCursorException()
  {
    super("Invalid cursor. Start again from the first page.");
  }

}
