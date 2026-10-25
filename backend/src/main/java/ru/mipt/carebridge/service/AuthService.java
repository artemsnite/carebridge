package ru.mipt.carebridge.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.mipt.carebridge.dto.RegisterRequest;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.EmailAlreadyRegisteredException;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(RegisterRequest request) {
        String email = request.getEmail().trim();

        if (userRepository.findByEmail(email).isPresent()) {
            throw new EmailAlreadyRegisteredException();
        }

        String timeZone = request.getTimeZone();

        if (timeZone == null || timeZone.isBlank()) {
            timeZone = "Europe/Moscow";
        }

        try {
            ZoneId.of(timeZone);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException(
                    "Указан неизвестный часовой пояс"
            );
        }

        Instant now = Instant.now();

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setName(request.getName());
        user.setTimeZone(timeZone);
        user.setEmailVerified(false);
        user.setAcceptedTermsAt(now);
        user.setCreatedAt(now);

        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyRegisteredException();
        }
    }
}