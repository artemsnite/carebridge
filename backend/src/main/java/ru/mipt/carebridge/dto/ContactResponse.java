package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.CircleContact;
import ru.mipt.carebridge.entity.ContactKind;
import java.time.Instant;
import java.util.UUID;

public record ContactResponse(UUID id, ContactKind kind, String name, String phone,
                              String address, String note, Instant createdAt) {
    public static ContactResponse from(CircleContact c) {
        return new ContactResponse(c.getId(), c.getKind(), c.getName(), c.getPhone(),
                c.getAddress(), c.getNote(), c.getCreatedAt());
    }
}
