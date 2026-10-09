package com.campus.stationery.catalog.dto;

import java.time.OffsetDateTime;

// AI辅助初稿：公开返回字符串ID和明确时区。
public record CategoryResponse(String id, String name, int sortOrder,
                               OffsetDateTime createdAt, OffsetDateTime updatedAt) {}
