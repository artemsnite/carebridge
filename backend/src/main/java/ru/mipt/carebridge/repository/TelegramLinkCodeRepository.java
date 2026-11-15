package ru.mipt.carebridge.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ru.mipt.carebridge.entity.TelegramLinkCode;

import java.util.Optional;
import java.util.UUID;

public interface TelegramLinkCodeRepository
        extends JpaRepository<TelegramLinkCode, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT code
            FROM TelegramLinkCode code
            WHERE code.tokenHash = :tokenHash
            """)
    Optional<TelegramLinkCode> findByTokenHashForUpdate(
            @Param("tokenHash") String tokenHash
    );

    Optional<TelegramLinkCode>
    findFirstByUser_IdOrderByCreatedAtDesc(UUID userId);
}