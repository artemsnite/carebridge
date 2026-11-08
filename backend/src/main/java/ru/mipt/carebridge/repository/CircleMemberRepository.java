package ru.mipt.carebridge.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleMemberId;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CircleMemberRepository
        extends JpaRepository<CircleMember, CircleMemberId> {

    List<CircleMember> findAllByUserId(UUID userId);
    List<CircleMember> findAllByCircleId(UUID circleId);

    @Query("""
        select count(member)
        from CircleMember member
        where member.circleId = :circleId
        """)
    long countByCircleId(@Param("circleId") UUID circleId);

    boolean existsByCircleIdAndUserId(UUID circleId, UUID userId);

    Optional<CircleMember> findByCircleIdAndUserId(
            UUID circleId,
            UUID userId
    );
}