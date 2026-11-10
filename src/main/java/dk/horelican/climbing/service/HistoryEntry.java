package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Attempt;

import java.time.LocalDate;

/** One attempt in the history, with the session (Copenhagen day) it belongs to. */
public record HistoryEntry(Attempt attempt, LocalDate sessionDate)
{
}
