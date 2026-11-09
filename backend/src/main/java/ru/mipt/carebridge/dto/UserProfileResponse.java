package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.User;

import java.time.Instant;
import java.util.UUID;

public class UserProfileResponse {

    private UUID id;
    private String email;
    private boolean emailVerified;
    private String name;
    private String phone;
    private String timeZone;
    private String address;
    private String photoUrl;
    private Instant createdAt;

    public UserProfileResponse(
            UUID id,
            String email,
            boolean emailVerified,
            String name,
            String phone,
            String timeZone,
            String address,
            String photoUrl,
            Instant createdAt
    ) {
        this.id = id;
        this.email = email;
        this.emailVerified = emailVerified;
        this.name = name;
        this.phone = phone;
        this.timeZone = timeZone;
        this.address = address;
        this.photoUrl = photoUrl;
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

    public String getPhone() {
        return phone;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public String getAddress() {
        return address;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public static UserProfileResponse from(User user) {
        return from(user, null);
    }

    public static UserProfileResponse from(User user, String photoUrl) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.isEmailVerified(),
                user.getName(),
                user.getPhone(),
                user.getTimeZone(),
                user.getAddress(),
                photoUrl,
                user.getCreatedAt()
        );
    }
}