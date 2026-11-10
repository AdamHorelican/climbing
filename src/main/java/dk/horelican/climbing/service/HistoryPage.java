package dk.horelican.climbing.service;

import java.util.List;

/** One page of the history, newest first. nextCursor is null on the last page. */
public record HistoryPage(List<HistoryEntry> items, String nextCursor)
{
}
