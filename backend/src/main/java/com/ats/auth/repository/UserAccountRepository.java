package com.ats.auth.repository;

import com.ats.auth.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findBySubject(String subject);
    Optional<UserAccount> findFirstByEmailIgnoreCaseOrderById(String email);
}
