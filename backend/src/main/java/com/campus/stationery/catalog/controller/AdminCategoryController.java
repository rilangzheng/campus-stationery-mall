package com.campus.stationery.catalog.controller;

import com.campus.stationery.catalog.dto.*;
import com.campus.stationery.catalog.service.CategoryService;
import com.campus.stationery.common.response.ListResponse;
import com.campus.stationery.common.validation.IdParser;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

// /api/admin/**权限及CSRF由SecurityConfig统一执行。
@RestController @RequestMapping("/api/admin/categories")
public class AdminCategoryController {
    private final CategoryService service;
    public AdminCategoryController(CategoryService service){this.service=service;}
    @GetMapping public ListResponse<CategoryResponse> list(){return service.list();}
    @PostMapping public ResponseEntity<CategoryResponse> create(@RequestBody CategoryWrite body){body.validate(true);return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));}
    @PatchMapping("/{id}") public CategoryResponse update(@PathVariable String id,@RequestBody CategoryWrite body){body.validate(false);return service.update(IdParser.positive(id,"id"),body);}
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable String id){service.delete(IdParser.positive(id,"id"));}
}
