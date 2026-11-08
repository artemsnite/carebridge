package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;

import java.time.Instant;
import java.util.UUID;

public class CircleMemberResponse {

    private UUID userId;
    private String name;
    private String email;
    private CircleRole role;
    private Instant joinedAt;

    public CircleMemberResponse() {
    }

    public CircleMemberResponse(
            UUID userId,
            String name,
            String email,
            CircleRole role,
            Instant joinedAt
    ) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.role = role;
        this.joinedAt = joinedAt;
    }

    public static CircleMemberResponse from(
            CircleMember member,
            User user
    ) {
        return new CircleMemberResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                member.getRole(),
                member.getJoinedAt()
        );
    }

    public UUID getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public CircleRole getRole() {
        return role;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }
}