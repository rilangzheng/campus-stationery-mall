package com.campus.stationery.common.response;

import java.util.List;

// AI辅助初稿：无分页的分类列表。
public record ListResponse<T>(List<T> items) {}
