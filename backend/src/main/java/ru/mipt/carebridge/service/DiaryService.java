package ru.mipt.carebridge.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.DiaryEntryRequest;
import ru.mipt.carebridge.dto.DiaryEntryResponse;
import ru.mipt.carebridge.dto.DiaryPage;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.dto.WellbeingRequest;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.DiaryEntry;
import ru.mipt.carebridge.entity.DiaryEntryKind;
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

    /** Страница дневника, сначала новые; курсор — время и id последней записи страницы */
    public DiaryPage list(UUID circleId, String email, Cursor cursor, int limit) {
        require(circleId, email, Action.READ);
        var page = PageRequest.of(0, limit + 1);
        List<DiaryEntry> found = cursor == null
                ? entries.findPage(circleId, page)
                : entries.findPageBefore(circleId, cursor.createdAt(), cursor.id(), page);
        String nextCursor = null;
        if (found.size() > limit) {
            found = found.subList(0, limit);
            DiaryEntry last = found.getLast();
            nextCursor = new Cursor(last.getCreatedAt(), last.getId()).encode();
        }
        return new DiaryPage(found.stream().map(this::response).toList(), nextCursor);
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
        return response(entries.save(
                DiaryEntry.wellbeing(circleId, author, Instant.now(), request.mood().wellbeing())));
    }

    @Transactional
    public DiaryEntryResponse update(UUID circleId, UUID id, String email, DiaryEntryRequest request) {
        User user = require(circleId, email, Action.UPDATE);
        entries.lockByIdAndCircleId(id, circleId).orElseThrow(DiaryEntryNotFoundException::new);
        DiaryEntry entry = getEntry(circleId, id);
        // править можно только свои обычные записи
        if (entry.getKind() != DiaryEntryKind.NOTE || !entry.getAuthor().getId().equals(user.getId())) {
            throw new CircleAccessDeniedException();
        }
        entry.update(request, Instant.now());
        return response(entry);
    }

    @Transactional
    public void delete(UUID circleId, UUID id, String email) {
        User user = users.findByEmail(email).orElseThrow(UserNotFoundException::new);
        CircleRole role = permissions.require(circleId, user.getId(), DIARY, Action.DELETE);
        DiaryEntry entry = getEntry(circleId, id);
        // удалить обычную запись может её автор или владелец круга
        boolean allowed = entry.getAuthor().getId().equals(user.getId()) || role == CircleRole.OWNER;
        if (entry.getKind() != DiaryEntryKind.NOTE || !allowed) {
            throw new CircleAccessDeniedException();
        }
        entries.delete(entry);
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
                entry.getId(), entry.getKind(), new UserRef(author.getId(), author.getName()),
                entry.getCreatedAt(), entry.getUpdatedAt(), entry.getText(), entry.getWellbeing(),
                entry.vitals(), entry.getSosAlertId()
        );
    }

    /** Курсор страницы: «время/id» последней показанной записи */
    public record Cursor(Instant createdAt, UUID id) {
        public static Cursor decode(String value) {
            String[] parts = value.split("/", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException("Некорректный курсор");
            }
            return new Cursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
        }

        String encode() {
            return createdAt + "/" + id;
        }
    }
}
