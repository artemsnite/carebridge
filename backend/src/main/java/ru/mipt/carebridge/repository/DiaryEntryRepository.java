package ru.mipt.carebridge.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mipt.carebridge.entity.DiaryEntry;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiaryEntryRepository extends JpaRepository<DiaryEntry, UUID> {
    /** Первая страница дневника: сначала новые */
    @EntityGraph(attributePaths = "author")
    @Query("""
            select entry from DiaryEntry entry
            where entry.circleId = :circleId
            order by entry.createdAt desc, entry.id desc
            """)
    List<DiaryEntry> findPage(@Param("circleId") UUID circleId, Pageable page);

    /** Следующая страница: записи строго раньше курсора (время, id) */
    @EntityGraph(attributePaths = "author")
    @Query("""
            select entry from DiaryEntry entry
            where entry.circleId = :circleId
              and (entry.createdAt < :before or (entry.createdAt = :before and entry.id < :beforeId))
            order by entry.createdAt desc, entry.id desc
            """)
    List<DiaryEntry> findPageBefore(
            @Param("circleId") UUID circleId,
            @Param("before") Instant before,
            @Param("beforeId") UUID beforeId,
            Pageable page
    );

    Optional<DiaryEntry> findByIdAndCircleId(UUID id, UUID circleId);

    @Query(value = """
            SELECT id FROM diary_entries WHERE id = :id AND circle_id = :circleId FOR UPDATE
            """, nativeQuery = true)
    Optional<UUID> lockByIdAndCircleId(UUID id, UUID circleId);
}
