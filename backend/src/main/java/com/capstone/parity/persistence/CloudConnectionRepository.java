package com.capstone.parity.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CloudConnectionRepository extends JpaRepository<CloudConnection, Long> {
    List<CloudConnection> findAllByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<CloudConnection> findByIdAndUserId(Long id, Long userId);
    boolean existsByUserIdAndProviderAndAccountId(Long userId, String provider, String accountId);
}
