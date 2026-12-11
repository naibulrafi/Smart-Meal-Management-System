package com.smartmeal.repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import com.smartmeal.entity.TransactionEntity;
import com.smartmeal.entity.TransactionKind;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Data access for deposits and expenses, scoped per mess. */
public interface TransactionRepository extends JpaRepository<TransactionEntity, Long> {

        List<TransactionEntity> findByMessOwnerIdAndTxDateBetweenOrderByTxDateDescIdDesc(
                        Long messOwnerId, LocalDate from, LocalDate to);

        List<TransactionEntity> findByMemberIdOrderByTxDateDescIdDesc(Long memberId);

        void deleteByMemberId(Long memberId);

        @Modifying
        @Transactional
        void deleteByMessOwnerId(Long messOwnerId);

        /** Legacy rows that still need a mess assigned (startup backfill). */
        List<TransactionEntity> findByMessOwnerIdIsNull();

        @Query("select coalesce(sum(t.amount), 0) from TransactionEntity t "
                        + "where t.messOwnerId = :messOwnerId and t.kind = :kind "
                        + "and t.txDate between :from and :to")
        BigDecimal sumByKindBetween(@Param("messOwnerId") Long messOwnerId,
                        @Param("kind") TransactionKind kind,
                        @Param("from") LocalDate from,
                        @Param("to") LocalDate to);

        @Query("select coalesce(sum(t.amount), 0) from TransactionEntity t "
                        + "where t.kind = :kind and t.memberId = :memberId and t.txDate between :from and :to")
        BigDecimal sumByKindAndMemberBetween(@Param("kind") TransactionKind kind,
                        @Param("memberId") Long memberId,
                        @Param("from") LocalDate from,
                        @Param("to") LocalDate to);
}
