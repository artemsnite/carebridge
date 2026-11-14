package ru.mipt.carebridge.repository;

import ru.mipt.carebridge.entity.SosResponse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SosResponseRepository extends JpaRepository<SosResponse, UUID> {

    List<SosResponse> findAllByAlertId(UUID alertId);

    Optional<SosResponse> findByAlertIdAndUserId(UUID alertId, UUID userId);
}