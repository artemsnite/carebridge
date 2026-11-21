package ru.mipt.carebridge.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SecondaryRow;
import org.hibernate.type.SqlTypes;
import ru.mipt.carebridge.dto.MedicationRequest;
import ru.mipt.carebridge.dto.MedicationSchedule;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "medications")
@SecondaryTable(name = "medication_schedules", pkJoinColumns = @PrimaryKeyJoinColumn(name = "medication_id"))
@SecondaryRow(table = "medication_schedules", optional = false)
public class Medication {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID circleId;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MedicationForm form;

    @Column(nullable = false, length = 50)
    private String dosage;

    @Column(length = 50)
    private String amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MealRelation mealRelation;

    @Column(length = 500)
    private String note;

    @Column(length = 500)
    private String photoKey;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant cancelledAt;

    @Column(table = "medication_schedules", nullable = false)
    private boolean asNeeded;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(table = "medication_schedules", nullable = false, columnDefinition = "text[]")
    private List<String> times;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(table = "medication_schedules", nullable = false, columnDefinition = "integer[]")
    private List<Integer> daysOfWeek;

    @Column(table = "medication_schedules", nullable = false)
    private LocalDate startDate;

    @Column(table = "medication_schedules")
    private LocalDate endDate;

    protected Medication() {}

    public Medication(UUID circleId, Instant createdAt, MedicationRequest request) {
        this.circleId = circleId;
        this.createdAt = createdAt;
        update(request);
    }

    public void update(MedicationRequest request) {
        name = request.name().trim();
        form = request.form();
        dosage = request.dosage().trim();
        amount = request.amount();
        mealRelation = request.mealRelation();
        note = request.note();

        MedicationSchedule schedule = request.schedule();
        asNeeded = schedule.asNeeded();
        times = schedule.times().stream().sorted().toList();
        daysOfWeek = schedule.daysOfWeek().stream().sorted().toList();
        startDate = schedule.startDate();
        endDate = schedule.endDate();
    }

    public MedicationSchedule schedule() {
        return new MedicationSchedule(asNeeded, List.copyOf(times), List.copyOf(daysOfWeek), startDate, endDate);
    }

    public void cancel(Instant at) { cancelledAt = at; }
    public UUID getId() { return id; }
    public UUID getCircleId() { return circleId; }
    public String getName() { return name; }
    public MedicationForm getForm() { return form; }
    public String getDosage() { return dosage; }
    public String getAmount() { return amount; }
    public MealRelation getMealRelation() { return mealRelation; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
    public String getPhotoKey() { return photoKey; }
    public void setPhotoKey(String photoKey) { this.photoKey = photoKey; }
}
