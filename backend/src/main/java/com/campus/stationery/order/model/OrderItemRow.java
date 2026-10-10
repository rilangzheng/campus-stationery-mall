package com.campus.stationery.order.model;

import java.math.BigDecimal;

public class OrderItemRow {
    public Long id,orderId,productId;
    public String productName,specification;
    public BigDecimal unitPrice,lineTotal;
    public Integer quantity;
}
