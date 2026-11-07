package ru.mipt.carebridge.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.context.event.EventListener;
import org.springframework.security.web.session.HttpSessionDestroyedEvent;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class UserSessionStore {

    private final Map<String, Map<String, HttpSession>> sessions =
            new ConcurrentHashMap<>();

    public void register(String email, HttpSession session) {
        sessions.computeIfAbsent(email, ignored -> new ConcurrentHashMap<>())
                .put(session.getId(), session);
    }

    public void invalidateAll(String email) {
        Map<String, HttpSession> userSessions = sessions.remove(email);
        if (userSessions == null) {
            return;
        }

        userSessions.values().forEach(HttpSession::invalidate);
    }

    @EventListener
    public void onSessionDestroyed(HttpSessionDestroyedEvent event) {
        sessions.values().forEach(userSessions ->
                userSessions.remove(event.getId())
        );
    }
}
