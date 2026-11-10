package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.HoldColour;

/** The route an attempt in the history belongs to (it may be archived). */
public record HistoryRouteResponse(Long id, Discipline discipline, HoldColour holdColour, boolean archived)
{
}
