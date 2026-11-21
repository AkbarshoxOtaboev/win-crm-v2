package uz.script.wincrm.users.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import uz.script.wincrm.users.User;
import uz.script.wincrm.utils.Status;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    /** roles/permissions ham graph da — prod (open-in-view=false) da LazyInitializationException oldini oladi */
    @EntityGraph(attributePaths = {"filial", "roles", "roles.permissions", "warehouses"})
    Optional<User> findByUsername(String username);
    @EntityGraph(attributePaths = "filial")
    Optional<User> findByIdAndStatusNot(Long id, Status status);
    @EntityGraph(attributePaths = "filial")
    List<User> findAllByStatusNot(Status status);
    @EntityGraph(attributePaths = "filial")
    List<User> findAllByStatusNotAndFilial_Id(Status status, Long filialId);
    boolean existsByUsername(String username);

    @Query("SELECT DISTINCT u FROM User u JOIN u.roles r WHERE r.name = :roleName")
    List<User> findByRoleName(@Param("roleName") String roleName);
}
