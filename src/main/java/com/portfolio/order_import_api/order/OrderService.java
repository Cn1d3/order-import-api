package com.portfolio.order_import_api.order;

import com.portfolio.order_import_api.order.api.OrderResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class OrderService {

    private final OrderRepository repository;

    public OrderService(OrderRepository repository) {
        this.repository = repository;
    }

    public Optional<OrderResponse> findById(Long id) {
        return repository.findById(id)
                .map(this::toResponse);
    }

    public Page<OrderResponse> findAll(Pageable pageable){
        return repository.findAll(pageable).map(this::toResponse);
    }

    private OrderResponse toResponse(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getExternalOrderId(),
                order.getOrderedAt(),
                order.getTotalAmount()
        );
    }
}
