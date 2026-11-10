package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.HoldColour;
import jakarta.validation.constraints.NotNull;

/** Body for creating and editing a route. Whether the grade fits the discipline is checked in the service. */
public record RouteRequest(
    @NotNull(message = "is required") Discipline discipline,
    @NotNull(message = "is required") HoldColour holdColour,
    @NotNull(message = "is required") Long gradeId)
{
}
