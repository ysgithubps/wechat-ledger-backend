package com.ledger.repository;

import com.ledger.entity.ExpenseRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<ExpenseRecord, Long> {
    List<ExpenseRecord> findByWorkspaceIdOrderByMonthAscIdAsc(Long workspaceId);

    List<ExpenseRecord> findByWorkspaceIdAndHouseCodeOrderByIdAsc(Long workspaceId, String houseCode);

    Optional<ExpenseRecord> findByIdAndWorkspaceId(Long id, Long workspaceId);

    boolean existsByIdAndWorkspaceId(Long id, Long workspaceId);

    long deleteByWorkspaceIdAndHouseCode(Long workspaceId, String houseCode);

    long deleteByWorkspaceId(Long workspaceId);
}
