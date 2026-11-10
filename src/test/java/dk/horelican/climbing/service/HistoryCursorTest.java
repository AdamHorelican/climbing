package dk.horelican.climbing.service;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HistoryCursorTest
{

  @Test void decodingAnEncodedCursorGivesTheSamePosition()
  {
    // Microseconds, as PostgreSQL stores them.
    HistoryCursor cursor = new HistoryCursor(Instant.parse("2026-11-10T18:00:00.123456Z"), 42L);

    assertThat(HistoryCursor.decode(cursor.encode())).isEqualTo(cursor);
  }

  @Test void notBase64IsInvalid()
  {
    assertThatThrownBy(() -> HistoryCursor.decode("not a cursor!")).isInstanceOf(InvalidCursorException.class);
  }

  @Test void base64WithoutSeparatorIsInvalid()
  {
    assertThatThrownBy(() -> HistoryCursor.decode(base64("2026-11-10T18:00:00Z")))
        .isInstanceOf(InvalidCursorException.class);
  }

  @Test void badTimeIsInvalid()
  {
    assertThatThrownBy(() -> HistoryCursor.decode(base64("yesterday|42")))
        .isInstanceOf(InvalidCursorException.class);
  }

  @Test void badIdIsInvalid()
  {
    assertThatThrownBy(() -> HistoryCursor.decode(base64("2026-11-10T18:00:00Z|abc")))
        .isInstanceOf(InvalidCursorException.class);
  }

  private static String base64(String raw)
  {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

}
