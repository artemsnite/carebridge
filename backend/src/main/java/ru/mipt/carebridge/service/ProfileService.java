package ru.mipt.carebridge.service;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ru.mipt.carebridge.dto.UpdateProfileRequest;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.InvalidTimeZoneException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.UserRepository;

@Service
public class ProfileService {

    private static final long MAX_PHOTO_SIZE = 5 * 1024 * 1024;
    private final UserRepository userRepository;
    private final GarageStorageService storage;

    public ProfileService(UserRepository userRepository, GarageStorageService storage) {
        this.userRepository = userRepository;
        this.storage = storage;
    }

    @Transactional
    public User update(String email, UpdateProfileRequest request) {
        User user = findUser(email);
        if (request.name() != null) {
            user.setName(request.name().trim());
        }
        if (request.phone() != null) {
            user.setPhone(request.phone());
        }
        if (request.timeZone() != null) {
            try {
                ZoneId.of(request.timeZone().trim());
            } catch (DateTimeException exception) {
                throw new InvalidTimeZoneException();
            }
            user.setTimeZone(request.timeZone().trim());
        }
        if (request.address() != null) {
            user.setAddress(request.address().trim());
        }
        return userRepository.save(user);
    }

    @Transactional
    public User uploadPhoto(String email, MultipartFile file) {
        validatePhoto(file);
        User user = findUser(email);
        String key = "users/" + user.getId() + "/photo";
        storage.put(key, readPhoto(file), file.getContentType());
        String previousKey = user.getPhotoKey();
        user.setPhotoKey(key);
        User saved = userRepository.save(user);
        if (previousKey != null && !previousKey.equals(key)) {
            storage.delete(previousKey);
        }
        return saved;
    }

    @Transactional
    public void deletePhoto(String email) {
        User user = findUser(email);
        if (user.getPhotoKey() != null) {
            storage.delete(user.getPhotoKey());
            user.setPhotoKey(null);
            userRepository.save(user);
        }
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);
    }

    static void validatePhoto(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidPhotoException("Файл фото обязателен");
        }
        if (file.getSize() > MAX_PHOTO_SIZE) {
            throw InvalidPhotoException.tooLarge();
        }
        String contentType = file.getContentType();
        if (!"image/jpeg".equals(contentType) && !"image/png".equals(contentType)) {
            throw new InvalidPhotoException("Подойдёт JPEG или PNG");
        }
    }

    static byte[] readPhoto(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new InvalidPhotoException("Не удалось прочитать фото");
        }
    }

    public String photoUrl(User user) {
        return user.getPhotoKey() == null ? null : storage.signedUrl(user.getPhotoKey());
    }

    public static class InvalidPhotoException extends RuntimeException {
        private final boolean tooLarge;

        public InvalidPhotoException(String message) {
            this(message, false);
        }

        private InvalidPhotoException(String message, boolean tooLarge) {
            super(message);
            this.tooLarge = tooLarge;
        }

        public static InvalidPhotoException tooLarge() {
            return new InvalidPhotoException(
                    "Размер фото не должен превышать 5 МБ",
                    true
            );
        }

        public boolean isTooLarge() {
            return tooLarge;
        }
    }
}
