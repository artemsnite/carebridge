package ru.mipt.carebridge.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mipt.carebridge.entity.MedicalCard;
import java.util.UUID;

public interface MedicalCardRepository extends JpaRepository<MedicalCard, UUID> {}
