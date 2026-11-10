package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.model.RouteStatus;

import java.util.List;
import java.util.UUID;

public interface RouteService
{

  /**
   * Active routes, newest first, each with the given user's status on it. Every filter is optional (null = any).
   * Throws InvalidGradeException if gradeId is unknown or does not belong to the given discipline.
   */
  List<RouteWithStatus> findActive(String username, Discipline discipline, Long gradeId, HoldColour holdColour,
      RouteStatus myStatus);

  /** Also returns archived routes. Throws RouteNotFoundException if there is no such route. */
  Route findById(Long id);

  /**
   * Creates a route, idempotent per admin and key (see IdempotencyService): a retry returns the original route, it is
   * never reported as a duplicate. Throws InvalidGradeException if the grade is unknown or belongs to another
   * discipline, DuplicateRouteException if an identical active route exists.
   */
  CreateResult<Route> create(String adminUsername, UUID idempotencyKey, Discipline discipline, HoldColour holdColour,
      Long gradeId);

  /**
   * Changes all fields, including the grade. Throws RouteNotFoundException, RouteArchivedException for an archived
   * route, RouteHasAttemptsException if the discipline changes on a route that has attempts, InvalidGradeException,
   * or DuplicateRouteException if another active route has the new values, checked in that order.
   */
  Route update(Long id, Discipline discipline, HoldColour holdColour, Long gradeId);

  /** Archives a route for good; archiving an archived route changes nothing. Throws RouteNotFoundException. */
  void archive(Long id);

}
