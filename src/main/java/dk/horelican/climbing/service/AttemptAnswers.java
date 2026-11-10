package dk.horelican.climbing.service;

import dk.horelican.climbing.model.FeltDifficulty;
import dk.horelican.climbing.model.LeadOutcome;
import dk.horelican.climbing.model.Limiter;

/**
 * The climber's answers for one attempt. Which fields must be filled depends on the route's discipline; see
 * AttemptRules. Lead: leadOutcome, breaks, limiter (optional). Boulder: boulderFinished, tries (optional).
 */
public record AttemptAnswers(LeadOutcome leadOutcome, Integer breaks, Limiter limiter, Boolean boulderFinished,
                             Integer tries, FeltDifficulty feltDifficulty, String note)
{
}
