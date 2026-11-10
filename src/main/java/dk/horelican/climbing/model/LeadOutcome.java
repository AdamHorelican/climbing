package dk.horelican.climbing.model;

/** How a lead attempt ended. Stored as text. */
public enum LeadOutcome
{
  /** Topped without resting on the rope (breaks = 0). */
  CLEAN,
  /** Topped, but rested on the rope at least once (breaks >= 1). */
  TOPPED_WITH_BREAKS,
  /** Did not reach the top. */
  NOT_TOPPED
}
