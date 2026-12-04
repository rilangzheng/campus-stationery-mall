package com.campus.stationery.customer;

import com.campus.stationery.auth.model.AppPrincipal;
import com.campus.stationery.common.response.PageResponse;
import com.campus.stationery.common.validation.IdParser;
import com.campus.stationery.customer.CustomerActivityService.Customer;
import com.campus.stationery.customer.CustomerActivityService.ProductView;
import com.campus.stationery.customer.CustomerActivityService.Purchase;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
class CustomerActivityController {
    private final CustomerActivityService service;

    CustomerActivityController(CustomerActivityService service) {
        this.service = service;
    }

    @PostMapping("/api/customer-activity/product-views/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void recordView(@PathVariable String productId, @AuthenticationPrincipal AppPrincipal customer) {
        service.recordView(customer.id(), IdParser.positive(productId, "productId"));
    }

    @GetMapping("/api/admin/customers")
    PageResponse<Customer> list(@RequestParam MultiValueMap<String, String> params) {
        return service.list(PageQuery.parse(params, Set.of("page", "size", "keyword")));
    }

    @GetMapping("/api/admin/customers/{id}")
    Customer customer(@PathVariable String id) {
        return service.customer(IdParser.positive(id, "id"));
    }

    @GetMapping("/api/admin/customers/{id}/product-views")
    PageResponse<ProductView> views(@PathVariable String id, @RequestParam MultiValueMap<String, String> params) {
        return service.views(IdParser.positive(id, "id"), PageQuery.parse(params, Set.of("page", "size")));
    }

    @GetMapping("/api/admin/customers/{id}/purchases")
    PageResponse<Purchase> purchases(@PathVariable String id, @RequestParam MultiValueMap<String, String> params) {
        return service.purchases(IdParser.positive(id, "id"), PageQuery.parse(params, Set.of("page", "size")));
    }
}
