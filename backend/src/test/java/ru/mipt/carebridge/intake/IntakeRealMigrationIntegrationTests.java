package ru.mipt.carebridge.intake;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class IntakeRealMigrationIntegrationTests {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void alreadyDeployedV13CanUpgradeToV14AndMedicationPlanQueryUsesRealColumns() {
        var source = new DriverManagerDataSource(postgres.getJdbcUrl(),
                postgres.getUsername(), postgres.getPassword());
        var before = Flyway.configure().dataSource(source)
                .locations("classpath:db/migration").target(MigrationVersion.fromVersion("13")).load();
        before.migrate();
        var flyway = Flyway.configure().dataSource(source)
                .locations("classpath:db/migration").load();
        flyway.migrate();
        flyway.validate();

        var jdbc = new JdbcTemplate(source);
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM flyway_schema_history
                WHERE version = '14' AND success = true
                """, Integer.class));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_name = 'medications' AND column_name = 'cancelled_at'
                """, Integer.class));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_name = 'medications' AND column_name = 'created_at'
                """, Integer.class));
        assertDoesNotThrow(() -> new JdbcMedicationPlanSource(jdbc, new ObjectMapper()).activeSchedules());
    }
}
