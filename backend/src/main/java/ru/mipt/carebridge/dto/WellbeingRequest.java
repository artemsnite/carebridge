package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotNull;

public record WellbeingRequest(@NotNull Face face) {
    public enum Face {
        BAD(1),
        OK(3),
        GOOD(5);

        private final int mood;

        Face(int mood) {
            this.mood = mood;
        }

        public int mood() {
            return mood;
        }
    }
}
