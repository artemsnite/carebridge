package ru.mipt.carebridge.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ru.mipt.carebridge.entity.Task;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    @EntityGraph(attributePaths = "assignee")
    List<Task> findAllByCircleIdOrderByCreatedAtDescIdAsc(UUID circleId);

    Optional<Task> findByIdAndCircleId(UUID id, UUID circleId);

    @Modifying
    @Query(value = """
            UPDATE tasks SET assignee_id = :userId, status = 'IN_PROGRESS', taken_at = statement_timestamp()
            WHERE id = :taskId AND circle_id = :circleId
              AND status = 'OPEN' AND assignee_id IS NULL
            """, nativeQuery = true)
    int claim(UUID circleId, UUID taskId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select task from Task task where task.id = :taskId and task.circleId = :circleId")
    Optional<Task> findForCompletion(UUID circleId, UUID taskId);
}
