package ru.mipt.carebridge.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.mipt.carebridge.dto.LoginRequest;
import ru.mipt.carebridge.dto.RegisterRequest;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.EmailAlreadyRegisteredException;
import ru.mipt.carebridge.exception.InvalidCredentialsException;
import ru.mipt.carebridge.exception.InvalidTimeZoneException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EmailVerificationService emailVerificationService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailVerificationService = emailVerificationService;
    }

    @Transactional
    public User register(RegisterRequest request) {
        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (userRepository.findByEmail(email).isPresent()) {
            throw new EmailAlreadyRegisteredException();
        }

        String timeZone = request.getTimeZone();

        if (timeZone == null || timeZone.isBlank()) {
            timeZone = "Europe/Moscow";
        } else {
            timeZone = timeZone.trim();
        }

        try {
            ZoneId.of(timeZone);
        } catch (DateTimeException exception) {
            throw new InvalidTimeZoneException();
        }

        Instant now = Instant.now();

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setPasswordHash(
                passwordEncoder.encode(request.getPassword())
        );
        user.setName(request.getName().trim());
        user.setTimeZone(timeZone);
        user.setEmailVerified(false);
        user.setAcceptedTermsAt(now);
        user.setCreatedAt(now);

        try {
            User savedUser = userRepository.saveAndFlush(user);
            emailVerificationService.issueAndSend(savedUser);
            return savedUser;
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyRegisteredException();
        }
    }

    @Transactional(readOnly = true)
    public User login(LoginRequest request) {
        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPasswordHash()
        )) {
            throw new InvalidCredentialsException();
        }

        return user;
    }

    @Transactional(readOnly = true)
    public User getMe(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);
    }
}