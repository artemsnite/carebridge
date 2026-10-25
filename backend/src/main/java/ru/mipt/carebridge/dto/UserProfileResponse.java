package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.User;

import java.time.Instant;
import java.util.UUID;

public class UserProfileResponse {

    private UUID id;
    private String email;
    private boolean emailVerified;
    private String name;
    private String timeZone;
    private Instant createdAt;

    public UserProfileResponse(
            UUID id,
            String email,
            boolean emailVerified,
            String name,
            String timeZone,
            Instant createdAt
    ) {
        this.id = id;
        this.email = email;
        this.emailVerified = emailVerified;
        this.name = name;
        this.timeZone = timeZone;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public String getName() {
        return name;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.isEmailVerified(),
                user.getName(),
                user.getTimeZone(),
                user.getCreatedAt()
        );
    }
}
