package ru.mipt.carebridge.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mipt.carebridge.entity.Task;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    /** Открытые и в работе — по сроку (без срока в конце), потом выполненные с doneSince — сначала новые */
    @EntityGraph(attributePaths = {"assignee", "assignedBy", "createdBy"})
    @Query("""
            select task from Task task
            where task.circleId = :circleId
              and (task.status <> ru.mipt.carebridge.entity.TaskStatus.DONE or task.completedAt >= :doneSince)
            order by case when task.status = ru.mipt.carebridge.entity.TaskStatus.DONE then 1 else 0 end,
                     task.dueDate asc nulls last, task.completedAt desc, task.createdAt desc, task.id
            """)
    List<Task> findForList(@Param("circleId") UUID circleId, @Param("doneSince") Instant doneSince);

    @EntityGraph(attributePaths = {"assignee", "assignedBy", "createdBy"})
    Optional<Task> findByIdAndCircleId(UUID id, UUID circleId);

    /** «Беру на себя» одним условным обновлением: из одновременных запросов успешен только один */
    @Modifying(clearAutomatically = true)
    @Query(value = """
            UPDATE tasks SET assignee_id = :userId, assigned_by = :userId, status = 'IN_PROGRESS',
                             taken_at = statement_timestamp()
            WHERE id = :taskId AND circle_id = :circleId
              AND status = 'OPEN' AND assignee_id IS NULL
            """, nativeQuery = true)
    int take(UUID circleId, UUID taskId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select task from Task task where task.id = :taskId and task.circleId = :circleId")
    Optional<Task> lock(UUID circleId, UUID taskId);
}
