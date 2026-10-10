package com.campus.stationery.order.dto;
import java.time.OffsetDateTime;
import java.util.List;
public record OrderSummary(String id,String orderNo,String status,String totalAmount,String paymentMethod,
        OffsetDateTime createdAt,OffsetDateTime paidAt,OffsetDateTime shippedAt,OffsetDateTime completedAt,
        OffsetDateTime cancelledAt,List<String> allowedActions) {}
