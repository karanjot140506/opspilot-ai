
package opspilot_backend.auth.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import opspilot_backend.auth.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query(value = "select * from users where lower(btrim(email)) = lower(btrim(:email))", nativeQuery = true)
    List<User> findAllByNormalizedEmail(@Param("email") String email);
}
