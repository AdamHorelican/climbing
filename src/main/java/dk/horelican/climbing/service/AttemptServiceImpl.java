package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Attempt;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.repository.AttemptRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service public class AttemptServiceImpl implements AttemptService
{

  private final AttemptRepository attemptRepository;
  private final RouteService routeService;
  private final UserService userService;
  private final IdempotencyService idempotencyService;

  public AttemptServiceImpl(AttemptRepository attemptRepository, RouteService routeService, UserService userService,
      IdempotencyService idempotencyService)
  {
    this.attemptRepository = attemptRepository;
    this.routeService = routeService;
    this.userService = userService;
    this.idempotencyService = idempotencyService;
  }

  @Override @Transactional public CreateResult<Attempt> create(String username, UUID idempotencyKey, Long routeId,
      AttemptAnswers answers)
  {
    Route route = routeService.findById(routeId);
    if (route.isArchived())
    {
      throw new RouteArchivedException("This route is archived; no new attempts can be logged.");
    }
    AttemptAnswers cleaned = withCleanNote(answers);
    AttemptRules.validate(route.getDiscipline(), cleaned);
    Long userId = userService.findByUsername(username).getId();

    IdempotentResult result = idempotencyService.execute(username, idempotencyKey, IdempotentResource.ATTEMPT,
        fingerprint(routeId, cleaned), () -> attemptRepository.save(new Attempt(userId, route, cleaned.leadOutcome(),
            cleaned.breaks(), cleaned.limiter(), cleaned.boulderFinished(), cleaned.tries(), cleaned.feltDifficulty(),
            cleaned.note())).getId());
    return new CreateResult<>(findOwn(userId, result.resourceId()), result.status(), result.replayed());
  }

  @Override @Transactional(readOnly = true) public Attempt findOwn(String username, Long attemptId)
  {
    return findOwn(userService.findByUsername(username).getId(), attemptId);
  }

  @Override @Transactional(readOnly = true) public List<Attempt> historyOnRoute(String username, Long routeId)
  {
    routeService.findById(routeId); // 404 for an unknown route; archived routes are fine
    Long userId = userService.findByUsername(username).getId();
    return attemptRepository.findByUserIdAndRouteIdOrderByAttemptedAtDescIdDesc(userId, routeId);
  }

  @Override @Transactional(readOnly = true) public HistoryPage history(String username, int limit, String cursor)
  {
    HistoryCursor after = cursor == null ? null : HistoryCursor.decode(cursor);
    Long userId = userService.findByUsername(username).getId();
    // One extra row tells whether there is a next page, without a separate count query.
    Limit oneMore = Limit.of(limit + 1);
    List<Attempt> found = after == null
        ? attemptRepository.findHistory(userId, oneMore)
        : attemptRepository.findHistoryAfter(userId, after.attemptedAt(), after.id(), oneMore);
    List<Attempt> page = found.size() > limit ? found.subList(0, limit) : found;
    String nextCursor = null;
    if (found.size() > limit)
    {
      Attempt last = page.getLast();
      nextCursor = new HistoryCursor(last.getAttemptedAt(), last.getId()).encode();
    }
    List<HistoryEntry> items = page.stream()
        .map(attempt -> new HistoryEntry(attempt, SessionDates.of(attempt.getAttemptedAt())))
        .toList();
    return new HistoryPage(items, nextCursor);
  }

  // Also allowed on archived routes: it is the climber's own history (e.g. fixing a note later).
  @Override @Transactional public Attempt update(String username, Long attemptId, AttemptAnswers answers)
  {
    Attempt attempt = findOwn(username, attemptId);
    AttemptAnswers cleaned = withCleanNote(answers);
    AttemptRules.validate(attempt.getDiscipline(), cleaned);
    attempt.changeAnswers(cleaned.leadOutcome(), cleaned.breaks(), cleaned.limiter(), cleaned.boulderFinished(),
        cleaned.tries(), cleaned.feltDifficulty(), cleaned.note());
    return attempt;
  }

  @Override @Transactional public void delete(String username, Long attemptId)
  {
    attemptRepository.delete(findOwn(username, attemptId));
  }

  // The user id is part of every lookup, so someone else's attempt simply isn't found (404, not 403).
  private Attempt findOwn(Long userId, Long attemptId)
  {
    return attemptRepository.findByIdAndUserId(attemptId, userId).orElseThrow(AttemptNotFoundException::new);
  }

  // An empty or blank note is stored as "no note".
  private static AttemptAnswers withCleanNote(AttemptAnswers answers)
  {
    String note = answers.note() == null || answers.note().isBlank() ? null : answers.note().strip();
    return new AttemptAnswers(answers.leadOutcome(), answers.breaks(), answers.limiter(), answers.boulderFinished(),
        answers.tries(), answers.feltDifficulty(), note);
  }

  // Hashed, so the private note never ends up in plain text in the idempotency table. The note goes last, so text
  // containing "|" cannot be confused with the other fields.
  static String fingerprint(Long routeId, AttemptAnswers answers)
  {
    String canonical = "routeId=" + routeId + "|leadOutcome=" + answers.leadOutcome() + "|breaks=" + answers.breaks()
        + "|limiter=" + answers.limiter() + "|boulderFinished=" + answers.boulderFinished() + "|tries="
        + answers.tries() + "|feltDifficulty=" + answers.feltDifficulty() + "|note=" + answers.note();
    try
    {
      byte[] hash = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
      return "sha256:" + HexFormat.of().formatHex(hash);
    }
    catch (NoSuchAlgorithmException e)
    {
      throw new IllegalStateException("SHA-256 is always available in the JDK", e);
    }
  }

}
