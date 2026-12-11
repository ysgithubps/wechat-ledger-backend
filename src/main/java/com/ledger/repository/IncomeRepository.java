package com.ledger.repository;

import com.ledger.entity.IncomeRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IncomeRepository extends JpaRepository<IncomeRecord, Long> {
    List<IncomeRecord> findByWorkspaceIdOrderByMonthAscIdAsc(Long workspaceId);

    List<IncomeRecord> findByWorkspaceIdAndHouseCodeOrderByIdAsc(Long workspaceId, String houseCode);

    Optional<IncomeRecord> findByIdAndWorkspaceId(Long id, Long workspaceId);

    boolean existsByIdAndWorkspaceId(Long id, Long workspaceId);

    long deleteByWorkspaceIdAndHouseCode(Long workspaceId, String houseCode);

    long deleteByWorkspaceId(Long workspaceId);
}
