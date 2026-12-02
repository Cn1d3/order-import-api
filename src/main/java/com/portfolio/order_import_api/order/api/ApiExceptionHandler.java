package com.portfolio.order_import_api.order.api;

import com.portfolio.order_import_api.order.csv.CsvImportException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(CsvImportException.class)
    public ProblemDetail handleCsvImportException(CsvImportException exception) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(
            DataIntegrityViolationException exception
    ) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())
                    && "orders_external_order_id_key".equals(
                    violation.getConstraintName()
            )) {
                return ProblemDetail.forStatusAndDetail(
                        HttpStatus.CONFLICT,
                        "An order with this external_order_id already exists"
                );
            }

            cause = cause.getCause();
        }

        assert exception != null;
        throw exception;
    }
}
