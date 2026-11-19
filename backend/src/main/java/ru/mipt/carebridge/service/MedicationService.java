package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.mipt.carebridge.dto.MedicationRequest;
import ru.mipt.carebridge.dto.MedicationResponse;
import ru.mipt.carebridge.dto.MedicationSchedule;
import ru.mipt.carebridge.entity.Medication;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.exception.MedicationNotFoundException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.MedicationRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static ru.mipt.carebridge.service.PermissionMatrix.Action;
import static ru.mipt.carebridge.service.PermissionMatrix.Section.MEDICATION;

@Service
@Transactional(readOnly = true)
public class MedicationService {
    private final MedicationRepository medications;
    private final CircleRepository circles;
    private final UserRepository users;
    private final PermissionMatrix permissions;
    private final GarageStorageService storage;

    public MedicationService(MedicationRepository medications, CircleRepository circles, UserRepository users,
                             PermissionMatrix permissions, GarageStorageService storage) {
        this.medications = medications;
        this.circles = circles;
        this.users = users;
        this.permissions = permissions;
        this.storage = storage;
    }

    public List<MedicationResponse> list(UUID circleId, String email) {
        require(circleId, email, Action.READ);
        ZoneId zone = recipientZone(circleId);
        Instant now = Instant.now();
        return medications.findAllByCircleIdAndCancelledAtIsNullOrderByNameAscIdAsc(circleId).stream()
                .map(medication -> response(medication, zone, now, photoUrl(medication)))
                .toList();
    }

    public MedicationResponse get(UUID circleId, UUID id, String email) {
        require(circleId, email, Action.READ);
        Medication medication = medications.findByIdAndCircleIdAndCancelledAtIsNull(id, circleId)
                .orElseThrow(MedicationNotFoundException::new);
        return response(medication, recipientZone(circleId), Instant.now(), photoUrl(medication));
    }

    @Transactional
    public MedicationResponse create(UUID circleId, String email, MedicationRequest request) {
        require(circleId, email, Action.CREATE);
        ZoneId zone = recipientZone(circleId);
        Instant now = Instant.now();
        Medication medication = medications.save(new Medication(circleId, now, request));
        return response(medication, zone, now, null);
    }

    @Transactional
    public MedicationResponse update(UUID circleId, UUID id, String email, MedicationRequest request) {
        require(circleId, email, Action.UPDATE);
        Medication medication = lockMedication(circleId, id);
        medication.update(request);
        return response(medication, recipientZone(circleId), Instant.now(), photoUrl(medication));
    }

    @Transactional
    public void cancel(UUID circleId, UUID id, String email) {
        require(circleId, email, Action.DELETE);
        lockMedication(circleId, id).cancel(Instant.now());
    }

    @Transactional
    public MedicationResponse uploadPhoto(UUID circleId, UUID id, String email, MultipartFile file) {
        require(circleId, email, Action.UPDATE);
        Medication medication = lockMedication(circleId, id);
        ProfileService.validatePhoto(file);
        byte[] content = ProfileService.readPhoto(file);
        String key = "circles/" + circleId + "/medications/" + id + "/photo";
        MedicationResponse response = response(medication, recipientZone(circleId), Instant.now(), storage.signedUrl(key));
        storage.put(key, content, file.getContentType());
        medication.setPhotoKey(key);
        return response;
    }

    @Transactional
    public void deletePhoto(UUID circleId, UUID id, String email) {
        require(circleId, email, Action.UPDATE);
        Medication medication = lockMedication(circleId, id);
        if (medication.getPhotoKey() != null) {
            storage.delete(medication.getPhotoKey());
            medication.setPhotoKey(null);
        }
    }

    private void require(UUID circleId, String email, Action action) {
        UUID userId = users.findByEmail(email).orElseThrow(UserNotFoundException::new).getId();
        permissions.require(circleId, userId, MEDICATION, action);
    }

    private ZoneId recipientZone(UUID circleId) {
        return ZoneId.of(circles.findById(circleId).orElseThrow(CircleNotFoundException::new).getTimeZone());
    }

    private Medication lockMedication(UUID circleId, UUID id) {
        return medications.findForUpdateByIdAndCircleIdAndCancelledAtIsNull(id, circleId)
                .orElseThrow(MedicationNotFoundException::new);
    }

    private String photoUrl(Medication medication) {
        return medication.getPhotoKey() == null ? null : storage.signedUrl(medication.getPhotoKey());
    }

    private MedicationResponse response(Medication medication, ZoneId zone, Instant now, String photoUrl) {
        MedicationSchedule schedule = medication.schedule();
        return new MedicationResponse(
                medication.getId(), medication.getCircleId(), medication.getName(), medication.getForm(),
                medication.getDosage(), medication.getAmount(), medication.getMealRelation(), medication.getNote(),
                photoUrl, schedule, medication.getCreatedAt(), MedicationTiming.next(schedule, zone, now).orElse(null)
        );
    }
}
