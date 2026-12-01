package com.flowdesk.backend.repository;

import com.flowdesk.backend.entity.Permission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PermissionRepository extends JpaRepository<Permission, Long> {

    List<Permission> findByNameIn(Collection<String> names);

    List<Permission> findAllByOrderByNameAsc();
}
