package com.portfolio.order_import_api.order.report;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports/summary")
@Tag(name = "Reports", description = "Order statistics")
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "Get order summary",
            description = """
                Returns the total number of orders and their total amount.
                An empty database returns zero for both values.
                All amounts are assumed to use the same currency.
                """
    )
    @ApiResponse(
            responseCode = "200",
            description = "Order summary",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = SummaryResponse.class)
            )
    )
    public SummaryResponse getSummary(){
        return service.getSummary();
    }
}
