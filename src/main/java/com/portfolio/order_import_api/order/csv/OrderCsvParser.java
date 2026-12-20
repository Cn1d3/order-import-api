package com.portfolio.order_import_api.order.csv;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class OrderCsvParser {

    public List<OrderCsvRow> parse(Reader reader) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build();
        List<OrderCsvRow> rows = new ArrayList<>();

        try (CSVParser parser = CSVParser.parse(reader, format)) {
            List<String> requiredHeaders = List.of(
                    "external_order_id",
                    "ordered_at",
                    "total_amount"
            );
            Set<String> seenHeaders = new HashSet<>();
            for (String header : parser.getHeaderNames()) {
                if(!seenHeaders.add(header)){
                    throw new CsvImportException(
                            "CSV header contains duplicate column: " + header
                    );
                }
            }
            for (String header : requiredHeaders) {
                if (!parser.getHeaderMap().containsKey(header)) {
                    throw new CsvImportException(
                            "CSV header is missing required column: " + header
                    );
                }
            }
            Set<String> seenOrderIds = new HashSet<>();
            for (CSVRecord record : parser) {
                if (!record.isConsistent()) {
                    throw new CsvImportException(
                            "CSV record " + record.getRecordNumber()
                                    + ": number of values does not match the header"
                    );
                }
                String externalOrderId = record.get("external_order_id").trim();
                if (externalOrderId.isEmpty()) {
                    throw new CsvImportException(
                            "CSV record " + record.getRecordNumber() + ": external_order_id must not be blank"
                    );
                }
                if (!seenOrderIds.add(externalOrderId)) {
                    throw new CsvImportException(
                            "CSV record " + record.getRecordNumber()
                                    + ": duplicate external_order_id: " + externalOrderId
                    );
                }
                if (externalOrderId.length() > 255) {
                    throw new CsvImportException(
                            "CSV record " + record.getRecordNumber() + ": external_order_id must not exceed 255 characters"
                    );
                }

                Instant orderedAt;
                try {
                    orderedAt = OffsetDateTime.parse(
                            record.get("ordered_at").trim()
                    ).toInstant();
                } catch (DateTimeParseException e) {
                    throw new CsvImportException(
                            "CSV record " + record.getRecordNumber() + ": ordered_at must be a date-time with an offset", e
                    );
                }
                try {
                    BigDecimal totalAmount = new BigDecimal(record.get("total_amount").trim());
                    if (totalAmount.signum() < 0) {
                        throw new CsvImportException("CSV record " + record.getRecordNumber() + ": total_amount must not be negative"
                        );
                    }
                    if (totalAmount.scale() > 2) {
                        throw new CsvImportException(
                                "CSV record " + record.getRecordNumber()
                                        + ": total_amount must have at most two decimal places"
                        );
                    }
                    if (totalAmount.compareTo(new BigDecimal("9999999999999.99")) > 0) {
                        throw new CsvImportException(
                                "CSV record " + record.getRecordNumber()
                                        + ": total_amount must not exceed 9999999999999.99"
                        );
                    }

                    rows.add(new OrderCsvRow(externalOrderId, orderedAt, totalAmount));
                } catch (NumberFormatException e) {
                    throw new CsvImportException("CSV record " + record.getRecordNumber() + ": total_amount must be a decimal number", e);
                }
            }
        }
        catch (IOException | UncheckedIOException e) {
            throw new CsvImportException(
                    "CSV file could not be read or has invalid syntax",
                    e
            );
        }
        if (rows.isEmpty()) {
            throw new CsvImportException(
                    "CSV file must contain at least one order"
            );
        }
        return rows;
    }
}
