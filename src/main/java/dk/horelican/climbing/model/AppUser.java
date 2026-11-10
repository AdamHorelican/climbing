package dk.horelican.climbing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity @Table(name = "app_user") public class AppUser
{

  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

  @Column(nullable = false) private String username;

  // BCrypt hash, never the plain password. Deliberately no toString() that could log it.
  @Column(nullable = false) private String passwordHash;

  @Enumerated(EnumType.STRING) @Column(nullable = false) private Role role;

  @Column(nullable = false) private boolean active;

  @Column(nullable = false) private Instant createdAt;

  protected AppUser()
  {
  }

  public AppUser(String username, String passwordHash, Role role)
  {
    this.username = username;
    this.passwordHash = passwordHash;
    this.role = role;
    this.active = true;
    this.createdAt = Instant.now();
  }

  public void deactivate()
  {
    this.active = false;
  }

  public void changePasswordHash(String passwordHash)
  {
    this.passwordHash = passwordHash;
  }

  public Long getId()
  {
    return id;
  }

  public String getUsername()
  {
    return username;
  }

  public String getPasswordHash()
  {
    return passwordHash;
  }

  public Role getRole()
  {
    return role;
  }

  public boolean isActive()
  {
    return active;
  }

  public Instant getCreatedAt()
  {
    return createdAt;
  }

}
