package ru.mipt.carebridge.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import ru.mipt.carebridge.entity.Medication;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicationRepository extends JpaRepository<Medication, UUID> {
    List<Medication> findAllByCircleIdAndCancelledAtIsNullOrderByNameAscIdAsc(UUID circleId);

    Optional<Medication> findByIdAndCircleIdAndCancelledAtIsNull(UUID id, UUID circleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Medication> findForUpdateByIdAndCircleIdAndCancelledAtIsNull(UUID id, UUID circleId);
}
