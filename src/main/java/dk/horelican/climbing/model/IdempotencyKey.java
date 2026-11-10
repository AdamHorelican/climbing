package dk.horelican.climbing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Remembers a successful "create member" request so that a retry with the same key is answered, not repeated. */
@Entity @Table(name = "idempotency_key") public class IdempotencyKey
{

  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

  @Column(nullable = false) private UUID idempotencyKey;

  @Column(nullable = false) private Long adminId;

  @Column(nullable = false) private Long createdUserId;

  @Column(nullable = false) private int responseStatus;

  @Column(nullable = false) private Instant createdAt;

  protected IdempotencyKey()
  {
  }

  public IdempotencyKey(UUID idempotencyKey, Long adminId, Long createdUserId, int responseStatus)
  {
    this.idempotencyKey = idempotencyKey;
    this.adminId = adminId;
    this.createdUserId = createdUserId;
    this.responseStatus = responseStatus;
    this.createdAt = Instant.now();
  }

  public Long getId()
  {
    return id;
  }

  public UUID getIdempotencyKey()
  {
    return idempotencyKey;
  }

  public Long getAdminId()
  {
    return adminId;
  }

  public Long getCreatedUserId()
  {
    return createdUserId;
  }

  public int getResponseStatus()
  {
    return responseStatus;
  }

  public Instant getCreatedAt()
  {
    return createdAt;
  }

}
