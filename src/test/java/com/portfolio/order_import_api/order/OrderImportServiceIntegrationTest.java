package com.portfolio.order_import_api.order;

import com.portfolio.order_import_api.order.csv.CsvImportException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import com.jayway.jsonpath.JsonPath;

import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderImportServiceIntegrationTest {

    @LocalServerPort
    private int port;

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private OrderImportService service;

    @Autowired
    private OrderRepository repository;

    @BeforeEach
    void clearOrders() {
        repository.deleteAllInBatch();
    }

    private ResponseEntity<String> uploadCsv(String csv) {
        ByteArrayResource file = new ByteArrayResource(
                csv.getBytes(StandardCharsets.UTF_8)
        ) {
            @Override
            public String getFilename() {
                return "orders.csv";
            }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", file);

        return RestClient.create("http://localhost:" + port)
                .post()
                .uri("/api/orders/import")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .onStatus(status -> status.isError(), (request, response) -> {})
                .toEntity(String.class);
    }

    @Test
    void importsAllValidOrders() throws IOException {
        String csv = """
                external_order_id,ordered_at,total_amount
                TEST-001,2026-11-14T18:30:00+01:00,149.90
                TEST-002,2026-11-14T19:00:00+01:00,25.00
                """;

        int importedCount = service.importOrders(new StringReader(csv));

        assertEquals(2, importedCount);
        assertEquals(2L, repository.count());

        List<Order> orders = repository.findAll();
        Order first = orders.stream()
                .filter(order -> order.getExternalOrderId().equals("TEST-001"))
                .findFirst()
                .orElseThrow();

        assertEquals(
                Instant.parse("2026-11-14T17:30:00Z"),
                first.getOrderedAt()
        );
        assertEquals(new BigDecimal("149.90"), first.getTotalAmount());
    }

    private ResponseEntity<String> get(String path) {
        return RestClient.create("http://localhost:" + port)
                .get()
                .uri(path)
                .retrieve()
                .onStatus(status -> status.isError(), (request, response) -> {})
                .toEntity(String.class);
    }

    @Test
    void savesNothingWhenSecondRecordIsInvalid() {
        String csv = """
                external_order_id,ordered_at,total_amount
                TEST-001,2026-11-14T18:30:00+01:00,149.90
                TEST-002,2026-11-14T19:00:00+01:00,abc
                """;

        assertThrows(
                CsvImportException.class,
                () -> service.importOrders(new StringReader(csv))
        );

        assertEquals(0L, repository.count());
    }

    @Test
    void rollsBackAllNewOrdersWhenExternalIdAlreadyExists() {
        repository.saveAndFlush(new Order(
                "EXISTING-001",
                Instant.parse("2026-11-14T17:30:00Z"),
                new BigDecimal("75.00")
        ));

        String csv = """
                external_order_id,ordered_at,total_amount
                NEW-001,2026-11-14T18:30:00+01:00,50.00
                EXISTING-001,2026-11-14T19:00:00+01:00,100.00
                """;

        assertThrows(
                DataIntegrityViolationException.class,
                () -> service.importOrders(new StringReader(csv))
        );

        List<Order> remainingOrders = repository.findAll();

        assertEquals(1, remainingOrders.size());
        assertEquals(
                "EXISTING-001",
                remainingOrders.get(0).getExternalOrderId()
        );
        assertEquals(
                new BigDecimal("75.00"),
                remainingOrders.get(0).getTotalAmount()
        );
    }
    @Test
    void importsOrdersThroughHttp() {
        String csv = """
            external_order_id,ordered_at,total_amount
            HTTP-001,2026-11-14T18:30:00+01:00,149.90
            HTTP-002,2026-11-14T19:00:00+01:00,25.00
            """;

        ByteArrayResource file = new ByteArrayResource(
                csv.getBytes(StandardCharsets.UTF_8)
        ) {
            @Override
            public String getFilename() {
                return "orders.csv";
            }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", file);

        RestClient client = RestClient.create(
                "http://localhost:" + port
        );

        ResponseEntity<String> response = uploadCsv(csv);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("{\"importedCount\":2}", response.getBody());
        assertEquals(2L, repository.count());
    }
    @Test
    void returnsBadRequestWhenCsvContainsInvalidAmount() {
        String csv = """
            external_order_id,ordered_at,total_amount
            HTTP-VALID,2026-11-14T18:30:00+01:00,50.00
            HTTP-INVALID,2026-11-14T19:00:00+01:00,abc
            """;

        ResponseEntity<String> response = uploadCsv(csv);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(
                "CSV record 2: total_amount must be a decimal number",
                JsonPath.read(response.getBody(), "$.detail")
        );
        assertEquals(0L, repository.count());
    }

    @Test
    void returnsConflictAndRollsBackImportWhenOrderAlreadyExists() {
        repository.saveAndFlush(new Order(
                "HTTP-EXISTING",
                Instant.parse("2026-11-14T17:30:00Z"),
                new BigDecimal("75.00")
        ));

        String csv = """
            external_order_id,ordered_at,total_amount
            HTTP-NEW,2026-11-14T18:30:00+01:00,50.00
            HTTP-EXISTING,2026-11-14T19:00:00+01:00,100.00
            """;

        ResponseEntity<String> response = uploadCsv(csv);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(
                "An order with this external_order_id already exists",
                JsonPath.read(response.getBody(), "$.detail")
        );

        List<Order> remainingOrders = repository.findAll();

        assertEquals(1, remainingOrders.size());
        assertEquals(
                "HTTP-EXISTING",
                remainingOrders.get(0).getExternalOrderId()
        );
        assertEquals(
                new BigDecimal("75.00"),
                remainingOrders.get(0).getTotalAmount()
        );
    }
    @Test
    void returnsExistingOrder() {
        Order saved = repository.saveAndFlush(new Order(
                "GET-001",
                Instant.parse("2026-11-14T17:30:00Z"),
                new BigDecimal("149.90")
        ));

        ResponseEntity<String> response = get("/api/orders/" + saved.getId());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(
                "GET-001",
                JsonPath.read(response.getBody(), "$.externalOrderId")
        );
        assertEquals(
                "2026-11-14T17:30:00Z",
                JsonPath.read(response.getBody(), "$.orderedAt")
        );
    }

    @Test
    void returnsNotFoundForMissingOrder() {
        ResponseEntity<String> response =
                get("/api/orders/9223372036854775807");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void returnsRequestedPageOfOrders() {
        repository.saveAndFlush(new Order(
                "PAGE-001",
                Instant.parse("2026-11-14T17:30:00Z"),
                new BigDecimal("10.00")
        ));
        repository.saveAndFlush(new Order(
                "PAGE-002",
                Instant.parse("2026-11-14T18:30:00Z"),
                new BigDecimal("20.00")
        ));

        ResponseEntity<String> response = get("/api/orders?page=1&size=1");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(
                "PAGE-002",
                JsonPath.read(response.getBody(), "$.content[0].externalOrderId")
        );
        assertEquals(1, (int) JsonPath.read(response.getBody(), "$.content.length()"));
        assertEquals(1, (int) JsonPath.read(response.getBody(), "$.page"));
        assertEquals(2, (int) JsonPath.read(response.getBody(), "$.totalElements"));
    }

    @Test
    void returnsZeroSummaryForEmptyDatabase() {
        ResponseEntity<String> response = get("/api/reports/summary");

        assertEquals(HttpStatus.OK, response.getStatusCode());

        Number totalOrders = JsonPath.read(response.getBody(), "$.totalOrders");
        Number totalAmount = JsonPath.read(response.getBody(), "$.totalAmount");

        assertEquals(0L, totalOrders.longValue());
        assertEquals(
                0,
                new BigDecimal(totalAmount.toString()).compareTo(BigDecimal.ZERO)
        );
    }
}