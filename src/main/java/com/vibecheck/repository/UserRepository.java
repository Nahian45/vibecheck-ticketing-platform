package com.vibecheck.repository;

import com.vibecheck.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Integer> {
    // Spring magically writes the SQL for this based on the method name
    User findByEmail(String email);
}