package com.fruitmachine.web;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsDatabaseConcurrencyConflictsTo409() {
        ProblemDetail integrity = handler.handleConcurrencyConflict(
                new DataIntegrityViolationException("duplicate key"));
        ProblemDetail optimistic = handler.handleConcurrencyConflict(
                new OptimisticLockingFailureException("stale version"));

        assertThat(integrity.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(integrity.getDetail()).doesNotContain("duplicate key");
        assertThat(optimistic.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(optimistic.getDetail()).doesNotContain("stale version");
    }

    @Test
    void mapsArithmeticOverflowTo409() {
        ProblemDetail overflow = handler.handleOverflow(new ArithmeticException("long overflow"));

        assertThat(overflow.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(overflow.getTitle()).isEqualTo("Balance Overflow");
    }

    @Test
    void unexpectedExceptionReturnsSafeGeneric500WithoutLeakingDetails() {
        ProblemDetail problem = handler.handleUnexpected(new RuntimeException("secret internal detail"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(problem.getDetail()).isEqualTo("An unexpected error occurred");
        assertThat(problem.getDetail()).doesNotContain("secret");
    }
}
