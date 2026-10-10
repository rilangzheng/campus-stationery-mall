package com.campus.stationery.order.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// MyBatis字段映射对象；仅用于持久层，不直接作为HTTP响应。
public class OrderRow {
    public Long id,userId;
    public String orderNo,requestKey,requestHash,status,receiverName,receiverPhone,receiverAddress,notificationEmail,paymentMethod;
    public BigDecimal totalAmount;
    public LocalDateTime createdAt,updatedAt,paidAt,shippedAt,completedAt,cancelledAt;
}
