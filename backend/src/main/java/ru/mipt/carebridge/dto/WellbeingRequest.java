package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotNull;

/** «Как я себя чувствую»: три лица переводятся в шкалу самочувствия 1–5 */
public record WellbeingRequest(@NotNull Mood mood) {
    public enum Mood {
        BAD(1),
        OK(3),
        GOOD(5);

        private final int wellbeing;

        Mood(int wellbeing) {
            this.wellbeing = wellbeing;
        }

        public int wellbeing() {
            return wellbeing;
        }
    }
}
