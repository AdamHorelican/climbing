package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.FeltDifficulty;
import dk.horelican.climbing.model.LeadOutcome;
import dk.horelican.climbing.model.Limiter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AttemptRulesTest
{

  private static final FeltDifficulty EASY = FeltDifficulty.EASY;

  // --- lead ---

  @Test void validLeadAttempts()
  {
    valid(Discipline.LEAD, lead(LeadOutcome.CLEAN, 0, Limiter.STRENGTH));
    valid(Discipline.LEAD, lead(LeadOutcome.TOPPED_WITH_BREAKS, 1, Limiter.TECHNIQUE));
    valid(Discipline.LEAD, lead(LeadOutcome.TOPPED_WITH_BREAKS, 5, null));
    valid(Discipline.LEAD, lead(LeadOutcome.NOT_TOPPED, 0, null));
    valid(Discipline.LEAD, lead(LeadOutcome.NOT_TOPPED, 3, Limiter.STRENGTH));
  }

  @Test void leadNeedsOutcomeAndBreaks()
  {
    invalid(Discipline.LEAD, lead(null, 0, null), "leadOutcome");
    invalid(Discipline.LEAD, lead(LeadOutcome.NOT_TOPPED, null, null), "breaks");
  }

  @Test void leadBreaksMustMatchOutcome()
  {
    invalid(Discipline.LEAD, lead(LeadOutcome.CLEAN, 1, null), "breaks: must be 0 for a clean ascent");
    invalid(Discipline.LEAD, lead(LeadOutcome.TOPPED_WITH_BREAKS, 0, null), "breaks: must be at least 1");
  }

  @Test void leadRejectsBoulderFields()
  {
    invalid(Discipline.LEAD, new AttemptAnswers(LeadOutcome.CLEAN, 0, null, true, null, EASY, null),
        "boulderFinished");
    invalid(Discipline.LEAD, new AttemptAnswers(LeadOutcome.CLEAN, 0, null, null, 2, EASY, null), "tries");
  }

  // --- boulder ---

  @Test void validBoulderAttempts()
  {
    valid(Discipline.BOULDER, boulder(true, 3));
    valid(Discipline.BOULDER, boulder(false, null));
  }

  @Test void boulderNeedsFinished()
  {
    invalid(Discipline.BOULDER, boulder(null, 2), "boulderFinished");
  }

  @Test void boulderRejectsLeadFields()
  {
    invalid(Discipline.BOULDER, new AttemptAnswers(LeadOutcome.CLEAN, null, null, true, null, EASY, null),
        "leadOutcome");
    invalid(Discipline.BOULDER, new AttemptAnswers(null, 0, null, true, null, EASY, null), "breaks");
    invalid(Discipline.BOULDER, new AttemptAnswers(null, null, Limiter.STRENGTH, true, null, EASY, null), "limiter");
  }

  // --- helpers ---

  private static AttemptAnswers lead(LeadOutcome outcome, Integer breaks, Limiter limiter)
  {
    return new AttemptAnswers(outcome, breaks, limiter, null, null, EASY, null);
  }

  private static AttemptAnswers boulder(Boolean finished, Integer tries)
  {
    return new AttemptAnswers(null, null, null, finished, tries, EASY, null);
  }

  private static void valid(Discipline discipline, AttemptAnswers answers)
  {
    assertThatCode(() -> AttemptRules.validate(discipline, answers)).doesNotThrowAnyException();
  }

  private static void invalid(Discipline discipline, AttemptAnswers answers, String messagePart)
  {
    assertThatThrownBy(() -> AttemptRules.validate(discipline, answers))
        .isInstanceOf(InvalidAttemptException.class)
        .hasMessageContaining(messagePart);
  }

}
