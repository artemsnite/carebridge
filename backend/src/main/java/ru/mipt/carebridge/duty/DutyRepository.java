package ru.mipt.carebridge.duty;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DutyRepository extends JpaRepository<Duty, UUID> {
    @Query("""
            SELECT d FROM Duty d JOIN FETCH d.user
            WHERE d.circleId = :circleId
            ORDER BY d.validFrom, d.startTime, d.id
            """)
    List<Duty> findForCircle(@Param("circleId") UUID circleId);

    @Query("""
            SELECT d FROM Duty d JOIN FETCH d.user
            WHERE d.circleId = :circleId AND d.id = :id
            """)
    Optional<Duty> findForCircle(@Param("circleId") UUID circleId, @Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT d FROM Duty d JOIN FETCH d.user
            WHERE d.circleId = :circleId AND d.id = :id
            """)
    Optional<Duty> lockForCircle(@Param("circleId") UUID circleId, @Param("id") UUID id);

    @Query("""
            SELECT d FROM Duty d JOIN FETCH d.user
            WHERE d.circleId = :circleId
              AND d.validFrom <= :date
              AND (d.validUntil IS NULL OR d.validUntil >= :date)
              AND EXISTS (SELECT m FROM CircleMember m
                          WHERE m.circleId = d.circleId AND m.userId = d.user.id)
            ORDER BY d.createdAt, d.id
            """)
    List<Duty> candidates(@Param("circleId") UUID circleId, @Param("date") LocalDate date);
}
