package ru.mipt.carebridge.dto;

import java.util.List;

/** Страница дневника: `nextCursor` нет — это последняя страница */
public record DiaryPage(List<DiaryEntryResponse> items, String nextCursor) {}
