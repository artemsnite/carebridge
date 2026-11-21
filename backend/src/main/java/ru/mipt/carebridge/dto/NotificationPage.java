package ru.mipt.carebridge.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationPage(List<NotificationResponse> items, String nextCursor, int unreadCount) {}
