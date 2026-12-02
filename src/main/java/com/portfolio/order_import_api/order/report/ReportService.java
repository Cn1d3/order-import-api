package com.portfolio.order_import_api.order.report;

import com.portfolio.order_import_api.order.OrderRepository;
import com.portfolio.order_import_api.order.OrderSummary;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
    private final OrderRepository repository;

    public ReportService(OrderRepository repository) {
        this.repository = repository;
    }

    public SummaryResponse getSummary() {
        OrderSummary summary = repository.getSummary();

        return new SummaryResponse(
                summary.getTotalOrders(),
                summary.getTotalAmount()
        );
    }
}
