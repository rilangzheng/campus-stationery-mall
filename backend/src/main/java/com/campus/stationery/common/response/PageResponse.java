package com.campus.stationery.common.response;

import java.util.List;

// AI辅助初稿：直接对应接口分页契约，不再包裹data字段。
public record PageResponse<T>(List<T> items, long total, int page, int size) {}
