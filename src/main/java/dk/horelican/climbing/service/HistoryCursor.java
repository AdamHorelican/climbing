package dk.horelican.climbing.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;

/**
 * Keyset position in the history: the (attempted_at, id) of the last attempt on the previous page. The next page
 * continues strictly after it in the order attempted_at DESC, id DESC. Sent to the client as an opaque base64url
 * string, so the client never builds or depends on its format.
 */
record HistoryCursor(Instant attemptedAt, Long id)
{

  String encode()
  {
    String raw = attemptedAt + "|" + id;
    return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

  static HistoryCursor decode(String cursor)
  {
    try
    {
      String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
      int separator = raw.indexOf('|');
      if (separator < 0)
      {
        throw new InvalidCursorException();
      }
      return new HistoryCursor(Instant.parse(raw.substring(0, separator)), Long.valueOf(raw.substring(separator + 1)));
    }
    catch (IllegalArgumentException | DateTimeParseException e) // NumberFormatException is an IllegalArgumentException
    {
      throw new InvalidCursorException();
    }
  }

}
