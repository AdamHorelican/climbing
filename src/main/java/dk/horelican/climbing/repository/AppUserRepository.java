package dk.horelican.climbing.repository;

import dk.horelican.climbing.model.AppUser;
import dk.horelican.climbing.model.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long>
{

  Optional<AppUser> findByUsername(String username);

  boolean existsByRole(Role role);

  boolean existsByUsername(String username);

  List<AppUser> findAllByOrderByUsernameAsc();

  /** SELECT ... FOR UPDATE: other transactions that lock the same row wait until this one commits. */
  @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select u from AppUser u where u.username = :username")
  Optional<AppUser> findByUsernameForUpdate(String username);

}
