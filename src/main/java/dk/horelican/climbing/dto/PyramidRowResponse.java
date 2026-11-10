package dk.horelican.climbing.dto;

/** One row of the grade pyramid: a grade and the number of successful attempts at it (may be 0). */
public record PyramidRowResponse(GradeResponse grade, long count)
{
}
