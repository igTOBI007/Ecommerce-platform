package com.aadil.ecommerce.repository;

import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(RoleName name);
}