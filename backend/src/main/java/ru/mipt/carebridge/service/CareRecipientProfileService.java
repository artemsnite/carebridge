package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.mipt.carebridge.dto.*;
import ru.mipt.carebridge.entity.*;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.*;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CareRecipientProfileService {
    private final CircleRepository circles;
    private final CircleMemberRepository members;
    private final CircleContactRepository contacts;
    private final MedicalCardRepository cards;
    private final UserRepository users;
    private final PermissionMatrix permissions;
    private final GarageStorageService storage;

    public CareRecipientProfileService(CircleRepository circles, CircleMemberRepository members,
            CircleContactRepository contacts, MedicalCardRepository cards, UserRepository users,
            PermissionMatrix permissions, GarageStorageService storage) {
        this.circles = circles; this.members = members; this.contacts = contacts;
        this.cards = cards; this.users = users; this.permissions = permissions; this.storage = storage;
    }

    @Transactional(readOnly = true)
    public MedicalCardResponse getCard(UUID circleId, String email) {
        CircleRole role = require(circleId, email, PermissionMatrix.Action.READ);
        MedicalCard card = cards.findById(circleId).orElseGet(() -> emptyCard(circleId));
        UserRef ref = card.getUpdatedBy() == null ? null : users.findById(card.getUpdatedBy())
                .map(u -> new UserRef(u.getId(), u.getName())).orElse(null);
        return MedicalCardResponse.from(card, ref);
    }

    @Transactional
    public MedicalCardResponse updateCard(UUID circleId, String email, MedicalCardRequest request) {
        CircleRole ignored = require(circleId, email, PermissionMatrix.Action.UPDATE);
        User user = user(email);
        MedicalCard card = cards.findById(circleId).orElseGet(() -> emptyCard(circleId));
        card.setDiagnoses(List.copyOf(request.diagnoses()));
        card.setAllergies(List.copyOf(request.allergies()));
        card.setBloodType(request.bloodType());
        card.setOmsPolicyNumber(request.omsPolicyNumber());
        card.setNotes(request.notes());
        card.setUpdatedAt(Instant.now());
        card.setUpdatedBy(user.getId());
        card = cards.save(card);
        return MedicalCardResponse.from(card, new UserRef(user.getId(), user.getName()));
    }

    @Transactional(readOnly = true)
    public List<ContactResponse> listContacts(UUID circleId, String email) {
        require(circleId, email, PermissionMatrix.Action.READ);
        return contacts.findAllByCircleIdOrderByCreatedAtAscIdAsc(circleId).stream()
                .map(ContactResponse::from).toList();
    }

    @Transactional
    public ContactResponse createContact(UUID circleId, String email, ContactRequest request) {
        require(circleId, email, PermissionMatrix.Action.UPDATE);
        CircleContact contact = newContact(circleId, request);
        return ContactResponse.from(contacts.save(contact));
    }

    @Transactional
    public ContactResponse updateContact(UUID circleId, UUID id, String email, ContactRequest request) {
        require(circleId, email, PermissionMatrix.Action.UPDATE);
        CircleContact contact = contacts.findByIdAndCircleId(id, circleId)
                .orElseThrow(CircleNotFoundException::new);
        apply(contact, request);
        return ContactResponse.from(contacts.save(contact));
    }

    @Transactional
    public void deleteContact(UUID circleId, UUID id, String email) {
        require(circleId, email, PermissionMatrix.Action.UPDATE);
        CircleContact contact = contacts.findByIdAndCircleId(id, circleId)
                .orElseThrow(CircleNotFoundException::new);
        contacts.delete(contact);
    }

    @Transactional
    public Circle updatePhoto(UUID circleId, String email, MultipartFile file) {
        require(circleId, email, PermissionMatrix.Action.UPDATE);
        if (file == null || file.isEmpty()) {
            throw new ProfileService.InvalidPhotoException("Файл фото обязателен");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw ProfileService.InvalidPhotoException.tooLarge();
        }
        if (!"image/jpeg".equals(file.getContentType())
                && !"image/png".equals(file.getContentType())) {
            throw new ProfileService.InvalidPhotoException("Подойдёт JPEG или PNG");
        }
        Circle circle = circle(circleId);
        String key = "circles/" + circleId + "/care-recipient/photo";
        try { storage.put(key, file.getBytes(), file.getContentType()); }
        catch (IOException e) { throw new ProfileService.InvalidPhotoException("Не удалось прочитать фото"); }
        if (circle.getPhotoKey() != null && !circle.getPhotoKey().equals(key)) {
            storage.delete(circle.getPhotoKey());
        }
        circle.setPhotoKey(key);
        return circles.save(circle);
    }

    @Transactional
    public void deletePhoto(UUID circleId, String email) {
        require(circleId, email, PermissionMatrix.Action.UPDATE);
        Circle circle = circle(circleId);
        if (circle.getPhotoKey() != null) { storage.delete(circle.getPhotoKey()); circle.setPhotoKey(null); circles.save(circle); }
    }

    private CircleRole require(UUID id, String email, PermissionMatrix.Action action) {
        return permissions.require(id, user(email).getId(), PermissionMatrix.Section.CIRCLE, action);
    }
    private User user(String email) { return users.findByEmail(email).orElseThrow(UserNotFoundException::new); }
    private Circle circle(UUID id) { return circles.findById(id).orElseThrow(CircleNotFoundException::new); }
    private MedicalCard emptyCard(UUID id) { MedicalCard c = new MedicalCard(); c.setCircleId(id); return c; }
    private CircleContact newContact(UUID id, ContactRequest r) {
        CircleContact c = new CircleContact(); c.setId(UUID.randomUUID()); c.setCircleId(id);
        c.setCreatedAt(Instant.now()); apply(c, r); return c;
    }
    private void apply(CircleContact c, ContactRequest r) {
        c.setKind(r.kind()); c.setName(r.name().trim()); c.setPhone(r.phone());
        c.setAddress(r.address()); c.setNote(r.note());
    }
}
