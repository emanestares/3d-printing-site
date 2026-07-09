package com.edgeextrude.printshop.repository;

import com.edgeextrude.printshop.model.Role;
import com.edgeextrude.printshop.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByRole(Role role);
}
