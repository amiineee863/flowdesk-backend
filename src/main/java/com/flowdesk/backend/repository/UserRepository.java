package com.flowdesk.backend.repository;

import com.flowdesk.backend.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<User> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<User> findWithRolesById(Long id);

    @EntityGraph(attributePaths = "roles")
    List<User> findDistinctByRolesNameInAndEnabledTrueOrderByFirstName(List<String> roleNames);

    boolean existsByRolesName(String roleName);

    @Query("select count(distinct u) from User u join u.roles r where r.name = 'ADMIN' and u.enabled = true")
    long countActiveAdmins();
}
