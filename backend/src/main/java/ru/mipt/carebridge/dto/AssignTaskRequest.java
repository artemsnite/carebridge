package ru.mipt.carebridge.dto;

import java.util.UUID;

/** Назначить исполнителя; assigneeId нет — снять исполнителя, задача снова открыта */
public record AssignTaskRequest(UUID assigneeId) {
}
