package com.campus.stationery.catalog.controller;
import com.campus.stationery.catalog.dto.*;
import com.campus.stationery.catalog.service.AdminProductService;
import com.campus.stationery.common.response.PageResponse;
import com.campus.stationery.common.validation.IdParser;
import org.springframework.http.*;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/admin/products")
public class AdminProductController {
    private final AdminProductService service;
    public AdminProductController(AdminProductService service){this.service=service;}
    @GetMapping public PageResponse<ProductResponse> list(@RequestParam MultiValueMap<String,String> params){return service.list(AdminProductQuery.from(params));}
    @GetMapping("/{id}") public ProductResponse detail(@PathVariable String id){return service.detail(IdParser.positive(id,"id"));}
    @PostMapping public ResponseEntity<ProductResponse> create(@RequestBody ProductWrite body){body.validate(true);return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));}
    @PatchMapping("/{id}") public ProductResponse update(@PathVariable String id,@RequestBody ProductWrite body){body.validate(false);return service.update(IdParser.positive(id,"id"),body);}
    @DeleteMapping("/{id}") public ResponseEntity<Void> delete(@PathVariable String id){service.delete(IdParser.positive(id,"id"));return ResponseEntity.noContent().build();}
}
