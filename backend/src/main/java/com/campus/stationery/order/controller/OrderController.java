package com.campus.stationery.order.controller;

import com.campus.stationery.auth.model.AppPrincipal;
import com.campus.stationery.common.validation.IdParser;
import com.campus.stationery.order.dto.*;
import com.campus.stationery.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.util.MultiValueMap;
import com.campus.stationery.common.response.PageResponse;

@RestController @RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;
    public OrderController(OrderService service) {this.service=service;}
    @GetMapping public PageResponse<OrderSummary> list(@AuthenticationPrincipal AppPrincipal user,@RequestParam MultiValueMap<String,String> params){return service.list(user.id(),OrderQuery.from(params));}
    @PostMapping public ResponseEntity<OrderDetail> create(@AuthenticationPrincipal AppPrincipal user,@Valid @RequestBody CreateOrderRequest request) {
        var result=service.createOrder(user.id(),request);
        return ResponseEntity.status(result.created()?HttpStatus.CREATED:HttpStatus.OK).body(result.order());
    }
    @GetMapping("/{id}") public OrderDetail detail(@AuthenticationPrincipal AppPrincipal user,@PathVariable String id) {
        return service.detail(user.id(),IdParser.positive(id,"id"));
    }
    @PostMapping("/{id}/mock-payment") public OrderDetail pay(@AuthenticationPrincipal AppPrincipal user,@PathVariable String id,@RequestBody EmptyOrderAction body){return service.mockPayment(user.id(),IdParser.positive(id,"id"));}
    @PostMapping("/{id}/cancel") public OrderDetail cancel(@AuthenticationPrincipal AppPrincipal user,@PathVariable String id,@RequestBody EmptyOrderAction body){return service.cancel(user.id(),IdParser.positive(id,"id"));}
    @PostMapping("/{id}/confirm-receipt") public OrderDetail confirmReceipt(@AuthenticationPrincipal AppPrincipal user,@PathVariable String id,@RequestBody EmptyOrderAction body){return service.confirmReceipt(user.id(),IdParser.positive(id,"id"));}
}
