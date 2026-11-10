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

import java.time.Instant;

/** A lead route or boulder on the wall. Never deleted: archived when it is taken down, so its history stays. */
@Entity @Table(name = "route") public class Route
{

  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

  @Enumerated(EnumType.STRING) @Column(nullable = false) private Discipline discipline;

  @Enumerated(EnumType.STRING) @Column(nullable = false) private HoldColour holdColour;

  // The database also checks (grade_id, discipline) together, so the grade always fits the discipline.
  @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "grade_id") private Grade grade;

  @Column(nullable = false) private boolean archived;

  @Column(nullable = false) private Instant createdAt;

  protected Route()
  {
  }

  public Route(Discipline discipline, HoldColour holdColour, Grade grade)
  {
    this.discipline = discipline;
    this.holdColour = holdColour;
    this.grade = grade;
    this.archived = false;
    this.createdAt = Instant.now();
  }

  public void update(Discipline discipline, HoldColour holdColour, Grade grade)
  {
    this.discipline = discipline;
    this.holdColour = holdColour;
    this.grade = grade;
  }

  /** Permanent: there is no way back. Archiving an archived route changes nothing. */
  public void archive()
  {
    this.archived = true;
  }

  public Long getId()
  {
    return id;
  }

  public Discipline getDiscipline()
  {
    return discipline;
  }

  public HoldColour getHoldColour()
  {
    return holdColour;
  }

  public Grade getGrade()
  {
    return grade;
  }

  public boolean isArchived()
  {
    return archived;
  }

  public Instant getCreatedAt()
  {
    return createdAt;
  }

}
