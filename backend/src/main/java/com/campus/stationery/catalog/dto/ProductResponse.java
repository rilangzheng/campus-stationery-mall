package com.campus.stationery.catalog.dto;

import java.time.OffsetDateTime;

// AI辅助初稿：金额使用两位小数字符串，避免前端浮点金额误差。
public record ProductResponse(String id, String categoryId, String categoryName, String name,
                              String specification, String description, String imagePath,
                              String price, int stock, String status,
                              OffsetDateTime createdAt, OffsetDateTime updatedAt) {}
