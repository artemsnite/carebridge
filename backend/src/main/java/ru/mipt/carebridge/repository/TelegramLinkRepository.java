package ru.mipt.carebridge.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mipt.carebridge.entity.TelegramLink;

import java.util.Optional;
import java.util.UUID;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, UUID> {

    Optional<TelegramLink> findByTelegramUserId(Long telegramUserId);

    boolean existsByUser_Id(UUID userId);

    void deleteByUser_Id(UUID userId);

    Optional<TelegramLink> findByUser_Id(UUID userId);
}
