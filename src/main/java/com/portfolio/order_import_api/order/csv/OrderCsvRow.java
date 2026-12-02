package com.portfolio.order_import_api.order.csv;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderCsvRow(
        String externalOrderId, Instant orderedAt, BigDecimal totalAmount
) {
}
