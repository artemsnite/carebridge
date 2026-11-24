package ru.mipt.carebridge.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import ru.mipt.carebridge.entity.SosAlert;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SosAlertRepository
        extends JpaRepository<SosAlert, UUID> {

    Optional<SosAlert> findByCircleIdAndIdempotencyKey(
            UUID circleId,
            UUID idempotencyKey
    );

    List<SosAlert> findAllByCircleIdOrderByCreatedAtDesc(
            UUID circleId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SosAlert> findByIdAndCircleId(
            UUID id,
            UUID circleId
    );
}