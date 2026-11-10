package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.HoldColour;

import java.time.Instant;

/** A route with its grade. "archived" is always false in the list; GET /{id} can also return archived routes. */
public record RouteResponse(Long id, Discipline discipline, HoldColour holdColour, GradeResponse grade,
                            Instant createdAt, boolean archived)
{
}
