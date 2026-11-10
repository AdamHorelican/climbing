package dk.horelican.climbing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

/**
 * One go on one route by one climber. Who, which route, the grade snapshot and the time are fixed when the attempt is
 * logged; only the answers can be changed later.
 */
@Entity @Table(name = "attempt") public class Attempt
{

  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

  @Column(nullable = false) private Long userId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "route_id") private Route route;

  // Copied from the route; the database checks (route_id, discipline) together.
  @Enumerated(EnumType.STRING) @Column(nullable = false) private Discipline discipline;

  // Snapshot of the route's grade at logging time, so a later route edit does not rewrite history.
  @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "grade_id") private Grade grade;

  @Column(nullable = false) private Instant attemptedAt;

  @Enumerated(EnumType.STRING) private LeadOutcome leadOutcome;

  private Integer breaks;

  @Enumerated(EnumType.STRING) private Limiter limiter;

  private Boolean boulderFinished;

  private Integer tries;

  @Enumerated(EnumType.STRING) @Column(nullable = false) private FeltDifficulty feltDifficulty;

  private String note;

  // Computed by the database (V10), the single definition of "successful". Read-only here; @Generated makes
  // Hibernate read it back after an insert or an answer change, so it is never stale within a transaction.
  @Column(insertable = false, updatable = false) @Generated(event = {EventType.INSERT, EventType.UPDATE})
  private boolean successful;

  protected Attempt()
  {
  }

  public Attempt(Long userId, Route route, LeadOutcome leadOutcome, Integer breaks, Limiter limiter,
      Boolean boulderFinished, Integer tries, FeltDifficulty feltDifficulty, String note)
  {
    this.userId = userId;
    this.route = route;
    this.discipline = route.getDiscipline();
    this.grade = route.getGrade();
    this.attemptedAt = Instant.now();
    changeAnswers(leadOutcome, breaks, limiter, boulderFinished, tries, feltDifficulty, note);
  }

  public void changeAnswers(LeadOutcome leadOutcome, Integer breaks, Limiter limiter, Boolean boulderFinished,
      Integer tries, FeltDifficulty feltDifficulty, String note)
  {
    this.leadOutcome = leadOutcome;
    this.breaks = breaks;
    this.limiter = limiter;
    this.boulderFinished = boulderFinished;
    this.tries = tries;
    this.feltDifficulty = feltDifficulty;
    this.note = note;
  }

  public Long getId()
  {
    return id;
  }

  public Long getUserId()
  {
    return userId;
  }

  public Route getRoute()
  {
    return route;
  }

  public Discipline getDiscipline()
  {
    return discipline;
  }

  public Grade getGrade()
  {
    return grade;
  }

  public Instant getAttemptedAt()
  {
    return attemptedAt;
  }

  public LeadOutcome getLeadOutcome()
  {
    return leadOutcome;
  }

  public Integer getBreaks()
  {
    return breaks;
  }

  public Limiter getLimiter()
  {
    return limiter;
  }

  public Boolean getBoulderFinished()
  {
    return boulderFinished;
  }

  public Integer getTries()
  {
    return tries;
  }

  public FeltDifficulty getFeltDifficulty()
  {
    return feltDifficulty;
  }

  public String getNote()
  {
    return note;
  }

  public boolean isSuccessful()
  {
    return successful;
  }

}
