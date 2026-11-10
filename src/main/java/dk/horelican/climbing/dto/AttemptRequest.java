package dk.horelican.climbing.dto;

import dk.horelican.climbing.model.FeltDifficulty;
import dk.horelican.climbing.model.LeadOutcome;
import dk.horelican.climbing.model.Limiter;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Answers for logging or editing an attempt. Lead: leadOutcome, breaks, limiter (optional). Boulder: boulderFinished,
 * tries (optional). Which fields are required or forbidden depends on the route's discipline, so that is checked in
 * the service; only the discipline-independent limits are checked here.
 */
public record AttemptRequest(
    LeadOutcome leadOutcome,
    @Min(value = 0, message = "must be 0 or more") Integer breaks,
    Limiter limiter,
    Boolean boulderFinished,
    @Min(value = 1, message = "must be 1 or more") Integer tries,
    @NotNull(message = "is required") FeltDifficulty feltDifficulty,
    @Size(max = 500, message = "must be at most 500 characters") String note)
{
}
