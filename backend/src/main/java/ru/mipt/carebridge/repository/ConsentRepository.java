package ru.mipt.carebridge.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mipt.carebridge.entity.Consent;

import java.util.Optional;
import java.util.UUID;

public interface ConsentRepository extends JpaRepository<Consent, UUID> {

    Optional<Consent> findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(
            UUID circleId
    );
}