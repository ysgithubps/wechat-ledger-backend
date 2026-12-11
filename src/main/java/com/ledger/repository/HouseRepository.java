package com.ledger.repository;

import com.ledger.entity.House;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface HouseRepository extends JpaRepository<House, Long> {
    List<House> findByWorkspaceIdOrderByIdAsc(Long workspaceId);

    Optional<House> findByIdAndWorkspaceId(Long id, Long workspaceId);

    boolean existsByCodeAndWorkspaceId(String code, Long workspaceId);

    long deleteByWorkspaceId(Long workspaceId);
}
