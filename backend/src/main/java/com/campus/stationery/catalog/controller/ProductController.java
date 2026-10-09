package com.campus.stationery.catalog.controller;

import com.campus.stationery.catalog.dto.ProductQuery;
import com.campus.stationery.catalog.dto.ProductResponse;
import com.campus.stationery.catalog.service.ProductService;
import com.campus.stationery.common.response.PageResponse;
import com.campus.stationery.common.validation.IdParser;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

// AI辅助初稿：统一校验查询输入，详情先解析正整数ID。
@RestController
public class ProductController {
    private final ProductService service;
    public ProductController(ProductService service) { this.service = service; }
    @GetMapping("/api/products")
    public PageResponse<ProductResponse> list(@RequestParam MultiValueMap<String, String> params) {
        return service.list(ProductQuery.from(params));
    }
    @GetMapping("/api/products/{id}")
    public ProductResponse detail(@PathVariable String id) { return service.detail(IdParser.positive(id, "id")); }
}
