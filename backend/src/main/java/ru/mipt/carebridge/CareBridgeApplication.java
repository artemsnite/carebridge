package ru.mipt.carebridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Точка входа. Один процесс: REST API, планировщик напоминаний, рассылка уведомлений. */
@SpringBootApplication
@EnableScheduling
public class CareBridgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(CareBridgeApplication.class, args);
    }
}
