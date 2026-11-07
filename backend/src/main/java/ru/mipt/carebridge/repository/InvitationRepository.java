package ru.mipt.carebridge.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mipt.carebridge.entity.Invitation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select invitation
        from Invitation invitation
        where invitation.tokenHash = :tokenHash
        """)
    Optional<Invitation> findByTokenHashForUpdate(
            @Param("tokenHash") String tokenHash
    );

    List<Invitation> findAllByCircle_IdOrderByCreatedAtDesc(UUID circleId);

    Optional<Invitation> findByIdAndCircle_Id(UUID id, UUID circleId);
}
