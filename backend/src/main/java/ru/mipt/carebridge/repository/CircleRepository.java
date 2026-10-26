package ru.mipt.carebridge.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mipt.carebridge.entity.Circle;

import java.util.UUID;

public interface CircleRepository extends JpaRepository<Circle, UUID> {
}