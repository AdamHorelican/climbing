package dk.horelican.climbing.repository;

import dk.horelican.climbing.model.IdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, Long>
{

  Optional<IdempotencyKey> findByAdminIdAndIdempotencyKey(Long adminId, UUID idempotencyKey);

  @Modifying @Query("delete from IdempotencyKey k where k.createdAt < :cutoff") void deleteCreatedBefore(Instant cutoff);

}
