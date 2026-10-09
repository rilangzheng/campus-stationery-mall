package com.campus.stationery.catalog.controller;

import com.campus.stationery.catalog.dto.CategoryResponse;
import com.campus.stationery.catalog.service.CategoryService;
import com.campus.stationery.common.response.ListResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// AI辅助初稿：HTTP入口只调用分类业务，不直接编写SQL。
@RestController
public class CategoryController {
    private final CategoryService service;
    public CategoryController(CategoryService service) { this.service = service; }
    @GetMapping("/api/categories")
    public ListResponse<CategoryResponse> list() { return service.list(); }
}
