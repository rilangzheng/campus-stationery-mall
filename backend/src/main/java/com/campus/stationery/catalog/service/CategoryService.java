package com.campus.stationery.catalog.service;

import com.campus.stationery.catalog.dto.CategoryResponse;
import com.campus.stationery.catalog.mapper.CategoryMapper;
import com.campus.stationery.common.response.ListResponse;
import org.springframework.stereotype.Service;
import java.time.ZoneOffset;

// AI辅助初稿：响应转换与查询编排，不在Controller暴露数据库实体。
@Service
public class CategoryService {
    private final CategoryMapper mapper;
    public CategoryService(CategoryMapper mapper) { this.mapper = mapper; }
    public ListResponse<CategoryResponse> list() {
        return new ListResponse<>(mapper.findAll().stream().map(c -> new CategoryResponse(
                c.getId().toString(), c.getName(), c.getSortOrder(),
                c.getCreatedAt().atOffset(ZoneOffset.ofHours(8)),
                c.getUpdatedAt().atOffset(ZoneOffset.ofHours(8)))).toList());
    }
}
