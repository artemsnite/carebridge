package ru.mipt.carebridge.push;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class PushSubscriptionService {
    private final JdbcTemplate jdbc;
    private final String publicKey;
    private final List<String> permittedHosts;

    public PushSubscriptionService(JdbcTemplate jdbc,
                                   @Value("${push.vapid.public-key:}") String publicKey,
                                   @Value("${push.allowed-hosts:fcm.googleapis.com,updates.push.services.mozilla.com,*.notify.windows.com}") String allowedHosts) {
        this.jdbc = jdbc;
        this.publicKey = publicKey;
        this.permittedHosts = List.of(allowedHosts.toLowerCase().split(","));
    }

    public String publicKey() {
        if (publicKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Web Push не настроен");
        }
        return publicKey;
    }

    @Transactional
    public void subscribe(UUID userId, PushSubscriptionRequest request) {
        validateEndpoint(request.endpoint());
        if (request.keys() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Нужны ключи подписки");
        }
        validateKey(request.keys().p256dh(), 65);
        validateKey(request.keys().auth(), 16);
        int updated = jdbc.update("""
                INSERT INTO push_subscriptions (id, user_id, endpoint, p256dh, auth)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (endpoint) DO UPDATE
                SET user_id = excluded.user_id,
                    p256dh = excluded.p256dh,
                    auth = excluded.auth
                WHERE push_subscriptions.user_id = excluded.user_id
                """, UUID.randomUUID(), userId, request.endpoint(), request.keys().p256dh(), request.keys().auth());
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Подписка принадлежит другому пользователю");
        }
    }

    @Transactional
    public void unsubscribe(UUID userId, String endpoint) {
        jdbc.update("DELETE FROM push_subscriptions WHERE user_id = ? AND endpoint = ?", userId, endpoint);
    }

    void validateEndpoint(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getRawUserInfo() != null
                    || uri.getPort() != -1 || uri.getFragment() != null || endpoint.length() > 2048) {
                throw new IllegalArgumentException();
            }
            String name = host.toLowerCase();
            if (permittedHosts.stream().map(String::trim).noneMatch(value ->
                    value.startsWith("*.") ? name.endsWith(value.substring(1)) : name.equals(value))) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Недопустимый адрес Web Push", ex);
        }
    }

    private void validateKey(String input, int length) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(input);
            if (decoded.length != length || (length == 65 && decoded[0] != 4)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректный ключ подписки", ex);
        }
    }
}
