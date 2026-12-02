package com.portfolio.order_import_api.order.api;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderResponse(
        Long id,
        String externalOrderId,
        Instant orderedAt,
        BigDecimal totalAmount
) {}
