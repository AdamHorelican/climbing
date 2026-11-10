package dk.horelican.climbing.model;

/** My progress on a route. Derived from my attempts on every request, never stored. */
public enum RouteStatus
{
  /** No attempts yet. */
  NOT_TRIED,
  /** Attempts exist, none successful. */
  TRIED,
  /** At least one successful attempt: lead CLEAN, or boulder finished. TOPPED_WITH_BREAKS does not count. */
  FINISHED
}
