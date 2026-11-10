package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.LeadOutcome;

/**
 * Which answers an attempt needs depends on the route's discipline (FR-11, FR-12). Simple per-field limits
 * (felt difficulty required, breaks >= 0, tries >= 1, note length) are Bean Validation on the request; the rules here
 * need the discipline. The database checks the same rules again (V8).
 */
final class AttemptRules
{

  private AttemptRules()
  {
  }

  static void validate(Discipline discipline, AttemptAnswers answers)
  {
    if (discipline == Discipline.LEAD)
    {
      require(answers.leadOutcome() != null, "leadOutcome: required for a lead attempt");
      require(answers.breaks() != null, "breaks: required for a lead attempt");
      forbid(answers.boulderFinished() != null, "boulderFinished: not allowed for a lead attempt");
      forbid(answers.tries() != null, "tries: not allowed for a lead attempt");
      require(answers.leadOutcome() != LeadOutcome.CLEAN || answers.breaks() == 0,
          "breaks: must be 0 for a clean ascent");
      require(answers.leadOutcome() != LeadOutcome.TOPPED_WITH_BREAKS || answers.breaks() >= 1,
          "breaks: must be at least 1 when topped with breaks");
    }
    else
    {
      require(answers.boulderFinished() != null, "boulderFinished: required for a boulder attempt");
      forbid(answers.leadOutcome() != null, "leadOutcome: not allowed for a boulder attempt");
      forbid(answers.breaks() != null, "breaks: not allowed for a boulder attempt");
      forbid(answers.limiter() != null, "limiter: not allowed for a boulder attempt");
    }
  }

  private static void require(boolean condition, String message)
  {
    if (!condition)
    {
      throw new InvalidAttemptException(message);
    }
  }

  private static void forbid(boolean condition, String message)
  {
    require(!condition, message);
  }

}
