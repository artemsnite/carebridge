package ru.mipt.carebridge.exception;

public class MedicationNotFoundException extends RuntimeException {
    public MedicationNotFoundException() {
        super("Препарат не найден");
    }
}
