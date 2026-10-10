package com.campus.stationery.order.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record OrderDetail(String id,String orderNo,String status,String totalAmount,String paymentMethod,
        OffsetDateTime createdAt,OffsetDateTime paidAt,OffsetDateTime shippedAt,OffsetDateTime completedAt,
        OffsetDateTime cancelledAt,List<String> allowedActions,CreateOrderRequest.Receiver receiver,
        String notificationEmail,List<Item> items) {
    public record Item(String id,String productId,String productName,String specification,String unitPrice,int quantity,String lineTotal) {}
}
