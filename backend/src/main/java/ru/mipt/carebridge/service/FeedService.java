package ru.mipt.carebridge.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.FeedItem;
import ru.mipt.carebridge.dto.FeedItemType;
import ru.mipt.carebridge.dto.FeedPage;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.FeedRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Instant;
import java.util.UUID;

@Service
public class FeedService {

    private final FeedRepository feed;
    private final UserRepository users;
    private final PermissionMatrix permissions;

    public FeedService(FeedRepository feed, UserRepository users, PermissionMatrix permissions) {
        this.feed = feed;
        this.users = users;
        this.permissions = permissions;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public FeedPage list(UUID circleId, String email, Cursor cursor, int limit) {
        UUID userId = users.findByEmail(email).orElseThrow(UserNotFoundException::new).getId();
        permissions.require(circleId, userId, PermissionMatrix.Section.FEED, PermissionMatrix.Action.READ);

        var page = PageRequest.of(0, limit + 1);
        var items = feed.findPage(circleId, cursor == null ? null : cursor.occurredAt(),
                cursor == null ? null : cursor.id(), page);
        String nextCursor = null;
        if (items.size() > limit) {
            items = items.subList(0, limit);
            var last = items.getLast();
            nextCursor = new Cursor(last.getOccurredAt(), last.getId()).encode();
        }
        return new FeedPage(items.stream().map(this::response).toList(), nextCursor);
    }

    private FeedItem response(FeedRepository.FeedRow row) {
        FeedItemType type = FeedItemType.valueOf(row.getType());
        UUID sourceId = row.getSourceId();
        UUID actorId = row.getActorId();
        UserRef actor = actorId == null ? null : new UserRef(actorId, row.getActorName());
        return new FeedItem(
                row.getId(), type, row.getOccurredAt(), actor, row.getTitle(), row.getBody(),
                type == FeedItemType.INTAKE ? sourceId : null,
                type == FeedItemType.DIARY ? sourceId : null,
                type == FeedItemType.VISIT ? sourceId : null,
                type == FeedItemType.TASK ? sourceId : null,
                type == FeedItemType.SOS ? sourceId : null
        );
    }

    /** Курсор страницы содержит время и ключ последней показанной записи */
    public record Cursor(Instant occurredAt, String id) {

        public static Cursor decode(String value) {
            var parts = value.split("/", -1);
            if (parts.length != 2 || !parts[1].matches("[A-Za-z0-9:.+-]{1,120}")) {
                throw new IllegalArgumentException("Некорректный курсор");
            }
            return new Cursor(Instant.parse(parts[0]), parts[1]);
        }

        String encode() {
            return occurredAt + "/" + id;
        }
    }
}
