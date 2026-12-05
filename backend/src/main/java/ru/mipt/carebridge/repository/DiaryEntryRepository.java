package ru.mipt.carebridge.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.mipt.carebridge.entity.DiaryEntry;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiaryEntryRepository extends JpaRepository<DiaryEntry, UUID> {
    @EntityGraph(attributePaths = "author")
    List<DiaryEntry> findAllByCircleIdOrderByCreatedAtDescIdDesc(UUID circleId);

    Optional<DiaryEntry> findByIdAndCircleId(UUID id, UUID circleId);

    @Query(value = """
            SELECT id FROM diary_entries WHERE id = :id AND circle_id = :circleId FOR UPDATE
            """, nativeQuery = true)
    Optional<UUID> lockByIdAndCircleId(UUID id, UUID circleId);
}
