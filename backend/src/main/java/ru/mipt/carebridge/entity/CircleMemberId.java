package ru.mipt.carebridge.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class CircleMemberId implements Serializable {

    private UUID circleId;
    private UUID userId;

    public CircleMemberId() {
    }

    public CircleMemberId(UUID circleId, UUID userId) {
        this.circleId = circleId;
        this.userId = userId;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof CircleMemberId that)) {
            return false;
        }
        return Objects.equals(circleId, that.circleId)
                && Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(circleId, userId);
    }
}