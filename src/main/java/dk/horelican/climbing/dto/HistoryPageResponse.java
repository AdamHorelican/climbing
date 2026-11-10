package dk.horelican.climbing.dto;

import java.util.List;

/** One page of the history. Pass nextCursor as ?cursor= to get the next page; it is null on the last page. */
public record HistoryPageResponse(List<HistoryItemResponse> items, String nextCursor)
{
}
