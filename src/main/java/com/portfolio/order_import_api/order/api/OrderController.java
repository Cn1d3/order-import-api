package com.portfolio.order_import_api.order.api;

import com.portfolio.order_import_api.order.OrderImportService;
import com.portfolio.order_import_api.order.OrderService;
import com.portfolio.order_import_api.order.csv.CsvImportException;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders", description = "Order import and retrieval")
public class OrderController {

    private final OrderService service;
    private final OrderImportService importService;

    public OrderController(OrderService service, OrderImportService importService) {
        this.service = service;
        this.importService = importService;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an order by its internal ID")
    @ApiResponse(
            responseCode = "200",
            description = "Order found",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = OrderResponse.class)
            )
    )
    @ApiResponse(
            responseCode = "404",
            description = "Order not found",
            content = @Content
    )
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable Long id){
        return ResponseEntity.of(service.findById(id));
    }

    @GetMapping
    @Operation(
            summary = "List orders",
            description = """
                Returns a page of orders.
                Page numbering starts at zero.
                Default page size is 20, sorted by id ascending.
                """
    )
    @ApiResponse(
            responseCode = "200",
            description = "Requested page of orders",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = OrderPageResponse.class)
            )
    )
    public OrderPageResponse getOrders(
            @ParameterObject
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        Page<OrderResponse> orders = service.findAll(pageable);

        return new OrderPageResponse(
                orders.getContent(),
                orders.getNumber(),
                orders.getSize(),
                orders.getTotalElements(),
                orders.getTotalPages()
        );
    }
    @PostMapping(
            value = "/import",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @Operation(
            summary = "Import orders from CSV",
            description = """
                Upload a UTF-8 CSV file with a header row.
                Required columns: external_order_id, ordered_at, total_amount.
                Column order may vary. Additional columns are ignored.

                Example:
                external_order_id,ordered_at,total_amount
                DOCS-001,2026-11-14T18:30:00+01:00,149.90

                external_order_id must be unique and contain 1–255 characters.
                ordered_at must include a UTC offset.
                total_amount must be between 0 and 9999999999999.99,
                with at most two decimal places.

                The import is transactional: either all orders are saved,
                or the entire import is rolled back.
                """
    )
    @ApiResponse(
            responseCode = "200",
            description = "Orders imported successfully",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = OrderImportResponse.class)
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "Empty file, invalid CSV structure or invalid order data",
            content = @Content(
                    mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)
            )
    )
    @ApiResponse(
            responseCode = "409",
            description = "An external order ID already exists in the database",
            content = @Content(
                    mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)
            )
    )
    public OrderImportResponse importOrders(
            @RequestParam("file") MultipartFile file
    ) throws IOException {
        if (file.isEmpty()) {
            throw new CsvImportException("CSV file must not be empty");
        }
        try (Reader reader = new InputStreamReader(
                file.getInputStream(), StandardCharsets.UTF_8
        )) {
            return new OrderImportResponse(importService.importOrders(reader));
        }
    }
}
