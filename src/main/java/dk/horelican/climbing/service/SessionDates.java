package dk.horelican.climbing.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** One session = one calendar day in the gym's time zone. Derived from attempted_at, never stored. */
public final class SessionDates
{

  static final ZoneId GYM_ZONE = ZoneId.of("Europe/Copenhagen");

  private SessionDates()
  {
  }

  /** The Copenhagen date of an instant; the zone rules handle summer (UTC+2) and winter (UTC+1) time. */
  public static LocalDate of(Instant instant)
  {
    return instant.atZone(GYM_ZONE).toLocalDate();
  }

}
