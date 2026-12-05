package ru.mipt.carebridge.exception;

public class DiaryEntryNotFoundException extends RuntimeException {
    public DiaryEntryNotFoundException() {
        super("Запись дневника не найдена");
    }
}
