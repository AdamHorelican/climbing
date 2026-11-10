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
import java.util.UUID;

/**
 * Remembers a successful "create" request so that a retry with the same key is answered, not repeated.
 * The fingerprint describes the request (e.g. "username=anna"), so a retry can be told apart from a different request
 * that reuses the key, even if the created resource was edited in the meantime.
 */
@Entity @Table(name = "idempotency_key") public class IdempotencyKey
{

  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;

  @Column(nullable = false) private UUID idempotencyKey;

  @Column(nullable = false) private Long adminId;

  @Enumerated(EnumType.STRING) @Column(nullable = false) private IdempotentResource resourceType;

  @Column(nullable = false) private Long resourceId;

  @Column(nullable = false) private String requestFingerprint;

  @Column(nullable = false) private int responseStatus;

  @Column(nullable = false) private Instant createdAt;

  protected IdempotencyKey()
  {
  }

  public IdempotencyKey(UUID idempotencyKey, Long adminId, IdempotentResource resourceType, Long resourceId,
      String requestFingerprint, int responseStatus)
  {
    this.idempotencyKey = idempotencyKey;
    this.adminId = adminId;
    this.resourceType = resourceType;
    this.resourceId = resourceId;
    this.requestFingerprint = requestFingerprint;
    this.responseStatus = responseStatus;
    this.createdAt = Instant.now();
  }

  /** True if this key was stored for exactly this kind of request with exactly this content. */
  public boolean matches(IdempotentResource resourceType, String requestFingerprint)
  {
    return this.resourceType == resourceType && this.requestFingerprint.equals(requestFingerprint);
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

  public IdempotentResource getResourceType()
  {
    return resourceType;
  }

  public Long getResourceId()
  {
    return resourceId;
  }

  public String getRequestFingerprint()
  {
    return requestFingerprint;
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
