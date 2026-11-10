package dk.horelican.climbing.repository;

import dk.horelican.climbing.model.Grade;

/** A grade and the number of the user's successful attempts at it. */
public record GradeCount(Grade grade, long count)
{
}
