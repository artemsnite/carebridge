package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.DiaryEntryRequest;
import ru.mipt.carebridge.dto.DiaryEntryResponse;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.dto.WellbeingRequest;
import ru.mipt.carebridge.entity.DiaryEntry;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.CircleAccessDeniedException;
import ru.mipt.carebridge.exception.DiaryEntryNotFoundException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.DiaryEntryRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static ru.mipt.carebridge.service.PermissionMatrix.Action;
import static ru.mipt.carebridge.service.PermissionMatrix.Section.DIARY;

@Service
@Transactional(readOnly = true)
public class DiaryService {
    private final DiaryEntryRepository entries;
    private final UserRepository users;
    private final PermissionMatrix permissions;

    public DiaryService(DiaryEntryRepository entries, UserRepository users, PermissionMatrix permissions) {
        this.entries = entries;
        this.users = users;
        this.permissions = permissions;
    }

    public List<DiaryEntryResponse> list(UUID circleId, String email) {
        require(circleId, email, Action.READ);
        return entries.findAllByCircleIdOrderByCreatedAtDescIdDesc(circleId).stream()
                .map(this::response)
                .toList();
    }

    public DiaryEntryResponse get(UUID circleId, UUID id, String email) {
        require(circleId, email, Action.READ);
        return response(getEntry(circleId, id));
    }

    @Transactional
    public DiaryEntryResponse create(UUID circleId, String email, DiaryEntryRequest request) {
        User author = require(circleId, email, Action.CREATE);
        return save(circleId, author, request);
    }

    @Transactional
    public DiaryEntryResponse recordWellbeing(UUID circleId, String email, WellbeingRequest request) {
        User author = require(circleId, email, Action.RECORD_WELLBEING);
        return save(circleId, author, new DiaryEntryRequest(null, request.face().mood(), null));
    }

    @Transactional
    public DiaryEntryResponse update(UUID circleId, UUID id, String email, DiaryEntryRequest request) {
        User user = require(circleId, email, Action.UPDATE);
        entries.lockByIdAndCircleId(id, circleId).orElseThrow(DiaryEntryNotFoundException::new);
        DiaryEntry entry = getEntry(circleId, id);
        if (!entry.getAuthor().getId().equals(user.getId())) {
            throw new CircleAccessDeniedException();
        }
        entry.update(request);
        return response(entry);
    }

    private DiaryEntryResponse save(UUID circleId, User author, DiaryEntryRequest request) {
        return response(entries.save(new DiaryEntry(circleId, author, Instant.now(), request)));
    }

    private User require(UUID circleId, String email, Action action) {
        User user = users.findByEmail(email).orElseThrow(UserNotFoundException::new);
        permissions.require(circleId, user.getId(), DIARY, action);
        return user;
    }

    private DiaryEntry getEntry(UUID circleId, UUID id) {
        return entries.findByIdAndCircleId(id, circleId).orElseThrow(DiaryEntryNotFoundException::new);
    }

    private DiaryEntryResponse response(DiaryEntry entry) {
        User author = entry.getAuthor();
        return new DiaryEntryResponse(
                entry.getId(), entry.getCircleId(), new UserRef(author.getId(), author.getName()),
                entry.getCreatedAt(), entry.getText(), entry.getMood(), entry.vitals(), entry.getSosAlertId()
        );
    }
}
