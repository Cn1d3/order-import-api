package com.portfolio.order_import_api.order.report;

import java.math.BigDecimal;

public record SummaryResponse(long totalOrders, BigDecimal totalAmount) {
}
