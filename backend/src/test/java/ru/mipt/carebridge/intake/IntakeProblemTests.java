package ru.mipt.carebridge.intake;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import ru.mipt.carebridge.exception.GlobalExceptionHandler;

import static org.junit.jupiter.api.Assertions.*;

class IntakeProblemTests {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void invalidRequestIsProblemJsonWithRussianDetail() {
        var response = handler.handleIntakeProblem(IntakeProblem.invalid("Неверное время"), request());
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_PROBLEM_JSON, response.getHeaders().getContentType());
        assertEquals("Неверное время", response.getBody().detail());
    }

    @Test
    void missingIntakeIsProblemJsonWithRussianDetail() {
        var response = handler.handleIntakeProblem(IntakeProblem.notFound(), request());
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Приём не найден", response.getBody().detail());
    }

    private MockHttpServletRequest request() {
        var request = new MockHttpServletRequest("GET", "/api/v1/circles/test/intakes");
        return request;
    }
}
