package com.portfolio.order_import_api.order;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    @Query(value = """
        SELECT COUNT(*) AS "totalOrders",
               COALESCE(SUM(total_amount), 0) AS "totalAmount"
        FROM orders
        """, nativeQuery = true)
    OrderSummary getSummary();
}