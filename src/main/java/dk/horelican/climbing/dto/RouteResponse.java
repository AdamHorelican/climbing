package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.RouteStatus;

import java.time.Instant;

/**
 * A route with its grade. "archived" is always false in the list; GET /{id} can also return archived routes.
 * "myStatus" is the current user's status on the route; only the list fills it, it is null everywhere else.
 */
public record RouteResponse(Long id, Discipline discipline, HoldColour holdColour, GradeResponse grade,
                            Instant createdAt, boolean archived, RouteStatus myStatus)
{
}
