package dk.horelican.climbing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

// Reference data seeded by Flyway: read-only at runtime, changes go in a new migration.
@Entity @Table(name = "grade") @Immutable public class Grade
{

  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

  @Enumerated(EnumType.STRING) @Column(nullable = false) private Discipline discipline;

  @Column(nullable = false) private String label;

  @Column(nullable = false) private int rank;

  protected Grade()
  {
  }

  public Long getId()
  {
    return id;
  }

  public Discipline getDiscipline()
  {
    return discipline;
  }

  public String getLabel()
  {
    return label;
  }

  public int getRank()
  {
    return rank;
  }

}
