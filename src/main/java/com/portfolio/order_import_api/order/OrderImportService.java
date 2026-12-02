package com.portfolio.order_import_api.order;

import com.portfolio.order_import_api.order.csv.OrderCsvParser;
import com.portfolio.order_import_api.order.csv.OrderCsvRow;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.Reader;
import java.util.List;

@Service
public class OrderImportService {
    private final OrderCsvParser parser;
    private final OrderRepository repository;

    public OrderImportService(OrderRepository repository, OrderCsvParser parser) {
        this.repository = repository;
        this.parser=parser;
    }

    @Transactional(rollbackFor = IOException.class)
    public int importOrders(Reader reader) throws IOException {
        List<OrderCsvRow> rows = parser.parse(reader);

        List<Order> orders = rows.stream()
                .map(row -> new Order(
                        row.externalOrderId(),
                        row.orderedAt(),
                        row.totalAmount()
                ))
                .toList();

        repository.saveAllAndFlush(orders);

        return orders.size();
    }
}
