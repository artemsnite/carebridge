package ru.mipt.carebridge.entity;

import jakarta.persistence.*;
import ru.mipt.carebridge.dto.DiaryEntryRequest;
import ru.mipt.carebridge.dto.VitalsDto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "diary_entries")
@SecondaryTable(name = "vitals", pkJoinColumns = @PrimaryKeyJoinColumn(name = "diary_entry_id"))
public class DiaryEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID circleId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(length = 2000)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DiaryEntryKind kind = DiaryEntryKind.NOTE;

    private Instant updatedAt;

    /** Самочувствие 1–5 (LOG-01); колонка называется mood с первой версии дневника */
    @Column(name = "mood")
    private Integer wellbeing;

    private UUID sosAlertId;

    @Column(table = "vitals")
    private Integer systolic;

    @Column(table = "vitals")
    private Integer diastolic;

    @Column(table = "vitals")
    private Integer pulse;

    @Column(table = "vitals")
    private BigDecimal temperature;

    @Column(table = "vitals")
    private BigDecimal glucose;

    @Column(table = "vitals")
    private BigDecimal weight;

    @Column(table = "vitals")
    private Integer saturation;

    protected DiaryEntry() {}

    public DiaryEntry(UUID circleId, User author, Instant createdAt, DiaryEntryRequest request) {
        this.circleId = circleId;
        this.author = author;
        this.createdAt = createdAt;
        apply(request);
    }

    public static DiaryEntry wellbeing(UUID circleId, User author, Instant createdAt, int wellbeing) {
        DiaryEntry entry = new DiaryEntry(circleId, author, createdAt, new DiaryEntryRequest(null, wellbeing, null));
        entry.kind = DiaryEntryKind.WELLBEING;
        return entry;
    }

    public static DiaryEntry fromResolvedSos(SosAlert alert, User author) {
        String comment = alert.getResolutionComment();
        String text = comment == null || comment.isBlank()
                ? "Тревога закрыта"
                : "Тревога закрыта: " + comment;
        DiaryEntry entry = new DiaryEntry(alert.getCircleId(), author, alert.getResolvedAt(),
                new DiaryEntryRequest(text, null, null));
        entry.sosAlertId = alert.getId();
        entry.kind = DiaryEntryKind.SOS_RESOLVED;
        return entry;
    }

    /** Правка записи автором: запоминаем время правки */
    public void update(DiaryEntryRequest request, Instant now) {
        apply(request);
        updatedAt = now;
    }

    private void apply(DiaryEntryRequest request) {
        text = request.text();
        wellbeing = request.wellbeing();
        VitalsDto vitals = request.vitals();
        systolic = vitals == null ? null : vitals.systolic();
        diastolic = vitals == null ? null : vitals.diastolic();
        pulse = vitals == null ? null : vitals.pulse();
        temperature = vitals == null ? null : vitals.temperature();
        glucose = vitals == null ? null : vitals.glucose();
        weight = vitals == null ? null : vitals.weight();
        saturation = vitals == null ? null : vitals.saturation();
    }

    public VitalsDto vitals() {
        VitalsDto vitals = new VitalsDto(systolic, diastolic, pulse, temperature, glucose, weight, saturation);
        return vitals.hasMeasurements() ? vitals : null;
    }

    public UUID getId() { return id; }
    public UUID getCircleId() { return circleId; }
    public User getAuthor() { return author; }
    public Instant getCreatedAt() { return createdAt; }
    public String getText() { return text; }
    public DiaryEntryKind getKind() { return kind; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Integer getWellbeing() { return wellbeing; }
    public UUID getSosAlertId() { return sosAlertId; }
}
