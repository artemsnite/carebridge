package ru.mipt.carebridge.dto;

import java.util.List;

/** Страница ленты: `nextCursor` нет — это последняя страница */
public record FeedPage(List<FeedItem> items, String nextCursor) {}
