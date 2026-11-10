package dk.horelican.climbing.controller;

import dk.horelican.climbing.service.AttemptNotFoundException;
import dk.horelican.climbing.service.CannotDeactivateSelfException;
import dk.horelican.climbing.service.DuplicateRouteException;
import dk.horelican.climbing.service.IdempotencyKeyReusedException;
import dk.horelican.climbing.service.InvalidAttemptException;
import dk.horelican.climbing.service.InvalidCursorException;
import dk.horelican.climbing.service.InvalidGradeException;
import dk.horelican.climbing.service.RouteArchivedException;
import dk.horelican.climbing.service.RouteHasAttemptsException;
import dk.horelican.climbing.service.RouteNotFoundException;
import dk.horelican.climbing.service.UserNotFoundException;
import dk.horelican.climbing.service.UsernameTakenException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Comparator;
import java.util.stream.Collectors;

/**
 * Turns errors into RFC 9457 Problem Details (application/problem+json). Extending ResponseEntityExceptionHandler
 * covers Spring MVC's own errors (missing header, malformed JSON, wrong parameter type, ...); the methods below map
 * the service's exceptions. Only short, fixed messages are returned, never stack traces or exception internals.
 */
@RestControllerAdvice public class ApiExceptionHandler extends ResponseEntityExceptionHandler
{

  @ExceptionHandler({UserNotFoundException.class, RouteNotFoundException.class, AttemptNotFoundException.class})
  ProblemDetail notFound(RuntimeException e)
  {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
  }

  @ExceptionHandler({UsernameTakenException.class, CannotDeactivateSelfException.class, RouteArchivedException.class,
      DuplicateRouteException.class, RouteHasAttemptsException.class})
  ProblemDetail conflict(RuntimeException e)
  {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
  }

  @ExceptionHandler({InvalidGradeException.class, InvalidAttemptException.class, InvalidCursorException.class})
  ProblemDetail badRequest(RuntimeException e)
  {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
  }

  @ExceptionHandler(IdempotencyKeyReusedException.class) ProblemDetail idempotencyKeyReused(
      IdempotencyKeyReusedException e)
  {
    return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
  }

  // Default detail is "Invalid request content."; list the broken fields instead, e.g. "password: must be 3-72 ...".
  @Override protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
      HttpHeaders headers, HttpStatusCode status, WebRequest request)
  {
    String detail = ex.getBindingResult().getFieldErrors().stream()
        .sorted(Comparator.comparing(FieldError::getField))
        .map(error -> error.getField() + ": " + error.getDefaultMessage())
        .collect(Collectors.joining("; "));
    ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
    return handleExceptionInternal(ex, body, headers, status, request);
  }

}
