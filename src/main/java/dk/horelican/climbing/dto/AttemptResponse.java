package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.FeltDifficulty;
import dk.horelican.climbing.model.LeadOutcome;
import dk.horelican.climbing.model.Limiter;

import java.time.Instant;

/** One attempt. "grade" is the snapshot taken when it was logged, not the route's current grade. */
public record AttemptResponse(Long id, Long routeId, Discipline discipline, GradeResponse grade, Instant attemptedAt,
                              LeadOutcome leadOutcome, Integer breaks, Limiter limiter, Boolean boulderFinished,
                              Integer tries, FeltDifficulty feltDifficulty, String note)
{
}
