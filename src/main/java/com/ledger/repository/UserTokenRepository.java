package com.ledger.repository;

import com.ledger.entity.UserToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface UserTokenRepository extends JpaRepository<UserToken, Long> {
    Optional<UserToken> findByToken(String token);

    void deleteByExpiresAtBefore(LocalDateTime time);
}
