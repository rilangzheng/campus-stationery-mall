package com.campus.stationery.cart.dto;
import com.campus.stationery.catalog.dto.ProductResponse;
import java.time.OffsetDateTime;
public record CartItemResponse(String id, int quantity, ProductResponse product, boolean available,
                               String unavailableReason, String lineTotal, OffsetDateTime updatedAt) {}
