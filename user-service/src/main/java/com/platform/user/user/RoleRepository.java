package com.platform.user.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface RoleRepository extends JpaRepository<Role, Short> {

    Optional<Role> findByName(String name);

    Set<Role> findByNameIn(Collection<String> names);
}
