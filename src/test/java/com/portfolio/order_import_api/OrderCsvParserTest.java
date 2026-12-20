package com.portfolio.order_import_api;

import com.portfolio.order_import_api.order.csv.CsvImportException;
import com.portfolio.order_import_api.order.csv.OrderCsvParser;
import com.portfolio.order_import_api.order.csv.OrderCsvRow;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class OrderCsvParserTest {
    @Test
    void parsesOrdersAndPreservesExternalIds() throws IOException {
        String csv = """
                external_order_id,ordered_at,total_amount
                00042,2026-11-14T18:30:00+01:00,149.90
                00043,2026-11-14T19:00:00+01:00,0.00
                """;

        OrderCsvParser parser = new OrderCsvParser();
        List<OrderCsvRow> rows = parser.parse(new StringReader(csv));

        assertEquals(2, rows.size());

        OrderCsvRow first = rows.get(0);
        assertEquals("00042", first.externalOrderId());
        assertEquals(Instant.parse("2026-11-14T17:30:00Z"), first.orderedAt());
        assertEquals(new BigDecimal("149.90"), first.totalAmount());

        OrderCsvRow second = rows.get(1);
        assertEquals("00043", second.externalOrderId());
        assertEquals(Instant.parse("2026-11-14T18:00:00Z"), second.orderedAt());
        assertEquals(new BigDecimal("0.00"), second.totalAmount());
    }
    @Test
    void rejectsNonNumericTotalAmount() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,abc
            """;

        OrderCsvParser parser = new OrderCsvParser();

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> parser.parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: total_amount must be a decimal number",
                error.getMessage()
        );
    }

    @Test
    void rejectsIncorrectDateFormat() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,abc,149.90
            """;

        OrderCsvParser parser = new OrderCsvParser();

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> parser.parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: ordered_at must be a date-time with an offset",
                error.getMessage()
        );
    }

    @Test
    void acceptsZeroTotalAmount() throws IOException {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,0
            """;

        OrderCsvParser parser = new OrderCsvParser();
        List<OrderCsvRow> rows = parser.parse(new StringReader(csv));

        assertEquals(1, rows.size());
        assertEquals(BigDecimal.ZERO, rows.get(0).totalAmount());
    }

    @Test
    void rejectsBlankExternalOrderId() {
        String csv = """
            external_order_id,ordered_at,total_amount
               ,2026-11-14T18:30:00+01:00,149.90
            """;

        OrderCsvParser parser = new OrderCsvParser();

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> parser.parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: external_order_id must not be blank",
                error.getMessage()
        );
    }

    @Test
    void rejectsExternalOrderIdLongerThan255Characters() {
        String csv = """
            external_order_id,ordered_at,total_amount
            %s,2026-11-14T18:30:00+01:00,149.90
            """.formatted("A".repeat(256));

        OrderCsvParser parser = new OrderCsvParser();

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> parser.parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: external_order_id must not exceed 255 characters",
                error.getMessage()
        );
    }

    @Test
    void acceptsExternalOrderIdWith255Characters() throws IOException {
        String externalOrderId = "A".repeat(255);
        String csv = """
            external_order_id,ordered_at,total_amount
            %s,2026-11-14T18:30:00+01:00,149.90
            """.formatted(externalOrderId);

        OrderCsvParser parser = new OrderCsvParser();
        List<OrderCsvRow> rows = parser.parse(new StringReader(csv));

        assertEquals(1, rows.size());
        assertEquals(externalOrderId, rows.get(0).externalOrderId());
    }

    @Test
    void rejectsNegativeTotalAmount() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,-0.01
            """;

        OrderCsvParser parser = new OrderCsvParser();

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> parser.parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: total_amount must not be negative",
                error.getMessage()
        );
    }

    @Test
    void rejectsTotalAmountWithMoreThanTwoDecimalPlaces() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,12.345
            """;

        OrderCsvParser parser = new OrderCsvParser();

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> parser.parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: total_amount must have at most two decimal places",
                error.getMessage()
        );
    }

    @Test
    void rejectsTotalAmountAboveMaximum() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,10000000000000.00
            """;

        OrderCsvParser parser = new OrderCsvParser();

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> parser.parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: total_amount must not exceed 9999999999999.99",
                error.getMessage()
        );
    }

    @Test
    void acceptsMaximumTotalAmount() throws IOException {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,9999999999999.99
            """;

        OrderCsvParser parser = new OrderCsvParser();
        List<OrderCsvRow> rows = parser.parse(new StringReader(csv));

        assertEquals(1, rows.size());
        assertEquals(
                new BigDecimal("9999999999999.99"),
                rows.get(0).totalAmount()
        );
    }
    @Test
    void rejectsMissingRequiredHeader() {
        String csv = """
            external_order_id,ordered_at
            00042,2026-11-14T18:30:00+01:00
            """;

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> new OrderCsvParser().parse(new StringReader(csv))
        );

        assertEquals(
                "CSV header is missing required column: total_amount",
                error.getMessage()
        );
    }

    @Test
    void acceptsReorderedHeadersAndAdditionalColumn() throws IOException {
        String csv = """
            total_amount,note,external_order_id,ordered_at
            149.90,test,00042,2026-11-14T18:30:00+01:00
            """;

        List<OrderCsvRow> rows =
                new OrderCsvParser().parse(new StringReader(csv));

        assertEquals(
                List.of(new OrderCsvRow(
                        "00042",
                        Instant.parse("2026-11-14T17:30:00Z"),
                        new BigDecimal("149.90")
                )),
                rows
        );
    }

    @Test
    void rejectsRecordWithTooFewValues() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00
            """;

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> new OrderCsvParser().parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: number of values does not match the header",
                error.getMessage()
        );
    }

    @Test
    void rejectsRecordWithTooManyValues() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,149.90,extra
            """;

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> new OrderCsvParser().parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 1: number of values does not match the header",
                error.getMessage()
        );
    }

    @Test
    void reportsNumberOfInconsistentRecord() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,149.90
            00043,2026-11-14T19:00:00+01:00
            """;

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> new OrderCsvParser().parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 2: number of values does not match the header",
                error.getMessage()
        );
    }
    @Test
    void rejectsDuplicateExternalOrderId() {
        String csv = """
            external_order_id,ordered_at,total_amount
            00042,2026-11-14T18:30:00+01:00,149.90
             00042 ,2026-11-14T19:00:00+01:00,25.00
            """;

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> new OrderCsvParser().parse(new StringReader(csv))
        );

        assertEquals(
                "CSV record 2: duplicate external_order_id: 00042",
                error.getMessage()
        );
    }
    @Test
    void rejectsUnclosedQuotedField() {
        String csv = """
            external_order_id,ordered_at,total_amount
            "IMPORT-BROKEN,2026-11-27T10:00:00+01:00,10.20
            """;

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> new OrderCsvParser().parse(new StringReader(csv))
        );

        assertEquals(
                "CSV file could not be read or has invalid syntax",
                error.getMessage()
        );
    }

    @Test
    void rejectsDuplicateCsvHeadersWithAClearMessage() {
        String csv = """
            external_order_id,ordered_at,total_amount,total_amount
            FIX-001,2026-11-14T18:30:00+01:00,10.00,999.00
            """;

        CsvImportException error = assertThrows(
                CsvImportException.class,
                () -> new OrderCsvParser().parse(new StringReader(csv))
        );

        assertEquals(
                "CSV header contains duplicate column: total_amount",
                error.getMessage()
        );
    }
}
