package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.FeltDifficulty;
import dk.horelican.climbing.model.LeadOutcome;
import dk.horelican.climbing.model.Limiter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * One attempt in the history. "grade" is the snapshot taken when it was logged. "sessionDate" is the day of
 * attemptedAt in Copenhagen time: attempts with the same sessionDate belong to the same session.
 */
public record HistoryItemResponse(Long id, Discipline discipline, Instant attemptedAt, LocalDate sessionDate,
                                  LeadOutcome leadOutcome, Integer breaks, Limiter limiter, Boolean boulderFinished,
                                  Integer tries, FeltDifficulty feltDifficulty, String note,
                                  HistoryRouteResponse route, GradeResponse grade)
{
}
