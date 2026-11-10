package dk.horelican.climbing.service;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Attempt;
import dk.horelican.climbing.model.Discipline;
import dk.horelican.climbing.model.FeltDifficulty;
import dk.horelican.climbing.model.Grade;
import dk.horelican.climbing.model.HoldColour;
import dk.horelican.climbing.model.IdempotentResource;
import dk.horelican.climbing.model.LeadOutcome;
import dk.horelican.climbing.model.Role;
import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.repository.AttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Limit;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttemptServiceImplTest
{

  private static final Long ANNA = 1L;
  private static final UUID KEY = UUID.randomUUID();

  private final AttemptRepository attemptRepository = mock(AttemptRepository.class);
  private final RouteService routeService = mock(RouteService.class);
  private final UserService userService = mock(UserService.class);
  private final IdempotencyService idempotencyService = mock(IdempotencyService.class);
  private final AttemptServiceImpl attemptService = new AttemptServiceImpl(attemptRepository, routeService,
      userService, idempotencyService);

  private final Grade lead6a = grade(13L, Discipline.LEAD, "6a");
  private final Grade lead6b = grade(14L, Discipline.LEAD, "6b");
  private final Route route = withId(new Route(Discipline.LEAD, HoldColour.RED, lead6a), 5L);

  @BeforeEach void givenAnna()
  {
    AppUser anna = new AppUser("anna", "hash", Role.MEMBER);
    ReflectionTestUtils.setField(anna, "id", ANNA);
    when(userService.findByUsername("anna")).thenReturn(anna);
    when(routeService.findById(5L)).thenReturn(route);
  }

  @Test void createCopiesTheRoutesCurrentGrade()
  {
    givenIdempotencyServiceRunsCreate();
    when(attemptRepository.save(any(Attempt.class))).thenAnswer(call -> withId((Attempt) call.getArgument(0), 9L));
    when(attemptRepository.findByIdAndUserId(eq(9L), eq(ANNA))).thenAnswer(call -> Optional.of(
        withId(new Attempt(ANNA, route, LeadOutcome.CLEAN, 0, null, null, null, FeltDifficulty.EASY, null), 9L)));

    attemptService.create("anna", KEY, 5L, cleanLead("great"));

    ArgumentCaptor<Attempt> saved = ArgumentCaptor.forClass(Attempt.class);
    verify(attemptRepository).save(saved.capture());
    assertThat(saved.getValue().getUserId()).isEqualTo(ANNA);
    assertThat(saved.getValue().getDiscipline()).isEqualTo(Discipline.LEAD);
    assertThat(saved.getValue().getGrade()).isSameAs(lead6a);
    // A later grade change on the route does not touch the attempt (it keeps its own reference).
    route.update(Discipline.LEAD, HoldColour.RED, lead6b);
    assertThat(saved.getValue().getGrade()).isSameAs(lead6a);
  }

  @Test void loggingOnArchivedRouteFailsBeforeTheAnswersAreChecked()
  {
    route.archive();

    assertThatThrownBy(() -> attemptService.create("anna", KEY, 5L, new AttemptAnswers(null, null, null, true, null,
        FeltDifficulty.EASY, null))).isInstanceOf(RouteArchivedException.class);
    verify(idempotencyService, never()).execute(any(), any(), any(), any(), any());
  }

  @Test void invalidAnswersAreRejectedBeforeAnythingIsSaved()
  {
    assertThatThrownBy(() -> attemptService.create("anna", KEY, 5L,
        new AttemptAnswers(LeadOutcome.CLEAN, 2, null, null, null, FeltDifficulty.EASY, null)))
        .isInstanceOf(InvalidAttemptException.class);
    verify(idempotencyService, never()).execute(any(), any(), any(), any(), any());
  }

  @Test void fingerprintIsAHashWithoutTheNoteText()
  {
    givenIdempotencyServiceRunsCreate();
    when(attemptRepository.save(any(Attempt.class))).thenAnswer(call -> withId((Attempt) call.getArgument(0), 9L));
    when(attemptRepository.findByIdAndUserId(9L, ANNA)).thenReturn(Optional.of(mock(Attempt.class)));

    attemptService.create("anna", KEY, 5L, cleanLead("my secret beta"));

    ArgumentCaptor<String> fingerprint = ArgumentCaptor.forClass(String.class);
    verify(idempotencyService).execute(eq("anna"), eq(KEY), eq(IdempotentResource.ATTEMPT), fingerprint.capture(),
        any());
    assertThat(fingerprint.getValue()).matches("sha256:[0-9a-f]{64}").doesNotContain("secret");
    // Different answers give a different fingerprint, so a reused key with other answers is detected (422).
    assertThat(AttemptServiceImpl.fingerprint(5L, cleanLead("my secret beta")))
        .isEqualTo(fingerprint.getValue())
        .isNotEqualTo(AttemptServiceImpl.fingerprint(5L, cleanLead("other note")))
        .isNotEqualTo(AttemptServiceImpl.fingerprint(6L, cleanLead("my secret beta")));
  }

  @Test void someoneElsesAttemptIsNotFound()
  {
    when(attemptRepository.findByIdAndUserId(9L, ANNA)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> attemptService.findOwn("anna", 9L)).isInstanceOf(AttemptNotFoundException.class);
    assertThatThrownBy(() -> attemptService.update("anna", 9L, cleanLead(null)))
        .isInstanceOf(AttemptNotFoundException.class);
    assertThatThrownBy(() -> attemptService.delete("anna", 9L)).isInstanceOf(AttemptNotFoundException.class);
    verify(attemptRepository, never()).delete(any());
  }

  @Test void updateValidatesWithTheAttemptsOwnDiscipline()
  {
    Attempt attempt = new Attempt(ANNA, route, LeadOutcome.CLEAN, 0, null, null, null, FeltDifficulty.EASY, null);
    when(attemptRepository.findByIdAndUserId(9L, ANNA)).thenReturn(Optional.of(attempt));

    // Boulder answers on a lead attempt.
    assertThatThrownBy(() -> attemptService.update("anna", 9L,
        new AttemptAnswers(null, null, null, true, null, FeltDifficulty.EASY, null)))
        .isInstanceOf(InvalidAttemptException.class);

    attemptService.update("anna", 9L, new AttemptAnswers(LeadOutcome.TOPPED_WITH_BREAKS, 2, null, null, null,
        FeltDifficulty.MAX_EFFORT, "  pumped  "));
    assertThat(attempt.getLeadOutcome()).isEqualTo(LeadOutcome.TOPPED_WITH_BREAKS);
    assertThat(attempt.getBreaks()).isEqualTo(2);
    assertThat(attempt.getNote()).isEqualTo("pumped");
  }

  @Test void blankNoteIsStoredAsNoNote()
  {
    Attempt attempt = new Attempt(ANNA, route, LeadOutcome.CLEAN, 0, null, null, null, FeltDifficulty.EASY, "old");
    when(attemptRepository.findByIdAndUserId(9L, ANNA)).thenReturn(Optional.of(attempt));

    attemptService.update("anna", 9L, cleanLead("   "));

    assertThat(attempt.getNote()).isNull();
  }

  // --- history ---

  @Test void historyAsksForOneMoreThanTheLimitAndGivesACursorWhenMoreExist()
  {
    Attempt newest = attemptAt("2026-11-10T18:00:00Z", 30L);
    Attempt middle = attemptAt("2026-11-10T17:00:00Z", 20L);
    Attempt oldest = attemptAt("2026-11-10T16:00:00Z", 10L);
    when(attemptRepository.findHistory(ANNA, Limit.of(3))).thenReturn(List.of(newest, middle, oldest));

    HistoryPage page = attemptService.history("anna", 2, null);

    assertThat(page.items()).extracting(HistoryEntry::attempt).containsExactly(newest, middle);
    assertThat(HistoryCursor.decode(page.nextCursor()))
        .isEqualTo(new HistoryCursor(Instant.parse("2026-11-10T17:00:00Z"), 20L));
  }

  @Test void historyHasNoCursorOnTheLastPage()
  {
    Attempt only = attemptAt("2026-11-10T18:00:00Z", 30L);
    when(attemptRepository.findHistory(ANNA, Limit.of(3))).thenReturn(List.of(only));

    HistoryPage page = attemptService.history("anna", 2, null);

    assertThat(page.items()).extracting(HistoryEntry::attempt).containsExactly(only);
    assertThat(page.nextCursor()).isNull();
  }

  @Test void historyContinuesAfterTheCursor()
  {
    Instant at = Instant.parse("2026-11-10T17:00:00Z");
    when(attemptRepository.findHistoryAfter(ANNA, at, 20L, Limit.of(3))).thenReturn(List.of());

    attemptService.history("anna", 2, new HistoryCursor(at, 20L).encode());

    verify(attemptRepository).findHistoryAfter(ANNA, at, 20L, Limit.of(3));
    verify(attemptRepository, never()).findHistory(any(), any());
  }

  @Test void historyGivesEachItemItsCopenhagenSessionDate()
  {
    // 23:30 in Copenhagen in winter (UTC+1) is still 10 November there, but 22:30 UTC.
    Attempt late = attemptAt("2026-11-10T22:30:00Z", 30L);
    when(attemptRepository.findHistory(ANNA, Limit.of(51))).thenReturn(List.of(late));

    HistoryPage page = attemptService.history("anna", 50, null);

    assertThat(page.items().getFirst().sessionDate()).isEqualTo(LocalDate.of(2026, 11, 10));
  }

  @Test void historyWithABadCursorFails()
  {
    assertThatThrownBy(() -> attemptService.history("anna", 50, "not a cursor"))
        .isInstanceOf(InvalidCursorException.class);
  }

  // --- helpers ---

  private Attempt attemptAt(String instant, Long id)
  {
    Attempt attempt = withId(new Attempt(ANNA, route, LeadOutcome.NOT_TOPPED, 0, null, null, null,
        FeltDifficulty.EASY, null), id);
    ReflectionTestUtils.setField(attempt, "attemptedAt", Instant.parse(instant));
    return attempt;
  }

  private static AttemptAnswers cleanLead(String note)
  {
    return new AttemptAnswers(LeadOutcome.CLEAN, 0, null, null, null, FeltDifficulty.EASY, note);
  }

  private void givenIdempotencyServiceRunsCreate()
  {
    when(idempotencyService.execute(any(), any(), any(), any(), any())).thenAnswer(call -> {
      Supplier<Long> create = call.getArgument(4);
      return new IdempotentResult(create.get(), 201, false);
    });
  }

  private static Grade grade(Long id, Discipline discipline, String label)
  {
    Grade grade = BeanUtils.instantiateClass(Grade.class);
    ReflectionTestUtils.setField(grade, "id", id);
    ReflectionTestUtils.setField(grade, "discipline", discipline);
    ReflectionTestUtils.setField(grade, "label", label);
    return grade;
  }

  private static <T> T withId(T entity, Long id)
  {
    ReflectionTestUtils.setField(entity, "id", id);
    return entity;
  }

}
