package com.portfolio.order_import_api.order;

import java.math.BigDecimal;

public interface OrderSummary {
    long getTotalOrders();
    BigDecimal getTotalAmount();
}