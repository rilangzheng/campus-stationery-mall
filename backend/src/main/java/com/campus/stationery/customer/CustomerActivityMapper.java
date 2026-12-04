package com.campus.stationery.customer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
interface CustomerActivityMapper {
    int recordView(@Param("customerId") long customerId, @Param("productId") long productId,
                   @Param("viewedAt") LocalDateTime viewedAt);
    long countCustomers(@Param("pattern") String pattern);
    List<CustomerRow> customers(@Param("pattern") String pattern, @Param("size") int size,
                                @Param("offset") long offset);
    CustomerRow customer(@Param("id") long id);
    long countViews(@Param("id") long id);
    List<ProductViewRow> views(@Param("id") long id, @Param("size") int size, @Param("offset") long offset);
    long countPurchases(@Param("id") long id);
    List<PurchaseRow> purchases(@Param("id") long id, @Param("size") int size, @Param("offset") long offset);

    record CustomerRow(Long id, String username, LocalDateTime createdAt) {}
    record ProductViewRow(Long id, Long productId, String productName, LocalDateTime viewedAt) {}
    record PurchaseRow(Long orderId, String orderNo, String status, BigDecimal totalAmount, LocalDateTime paidAt) {}
}
