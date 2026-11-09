package ru.mipt.carebridge.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mipt.carebridge.entity.CircleContact;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CircleContactRepository extends JpaRepository<CircleContact, UUID> {
    List<CircleContact> findAllByCircleIdOrderByCreatedAtAscIdAsc(UUID circleId);
    Optional<CircleContact> findByIdAndCircleId(UUID id, UUID circleId);
}
