package dk.horelican.climbing.service;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** One session = one calendar day in Copenhagen, whatever the UTC date is. */
class SessionDatesTest
{

  @Test void morningAndEveningOfTheSameDayAreOneSession()
  {
    // 09:00 and 19:00 Copenhagen winter time (UTC+1).
    assertThat(SessionDates.of(Instant.parse("2026-11-10T08:00:00Z")))
        .isEqualTo(SessionDates.of(Instant.parse("2026-11-10T18:00:00Z")))
        .isEqualTo(LocalDate.of(2026, 11, 10));
  }

  @Test void twoDaysAreTwoSessions()
  {
    assertThat(SessionDates.of(Instant.parse("2026-11-10T18:00:00Z")))
        .isNotEqualTo(SessionDates.of(Instant.parse("2026-11-11T18:00:00Z")));
  }

  @Test void lateEveningInSummerIsTheCopenhagenDate()
  {
    // 23:30 CEST (UTC+2) = 21:30 UTC, same day; 00:30 CEST on 16 July = 22:30 UTC on 15 July.
    assertThat(SessionDates.of(Instant.parse("2026-07-15T21:30:00Z"))).isEqualTo(LocalDate.of(2026, 7, 15));
    assertThat(SessionDates.of(Instant.parse("2026-07-15T22:30:00Z"))).isEqualTo(LocalDate.of(2026, 7, 16));
  }

  @Test void lateEveningInWinterIsTheCopenhagenDate()
  {
    // 23:30 CET (UTC+1) = 22:30 UTC, same day; 00:30 CET on 11 November = 23:30 UTC on 10 November.
    assertThat(SessionDates.of(Instant.parse("2026-11-10T22:30:00Z"))).isEqualTo(LocalDate.of(2026, 11, 10));
    assertThat(SessionDates.of(Instant.parse("2026-11-10T23:30:00Z"))).isEqualTo(LocalDate.of(2026, 11, 11));
  }

}
