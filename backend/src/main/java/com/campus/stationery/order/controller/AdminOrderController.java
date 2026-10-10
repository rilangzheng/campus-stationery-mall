package com.campus.stationery.order.controller;
import com.campus.stationery.order.service.OrderService;
import com.campus.stationery.order.dto.*;
import com.campus.stationery.common.response.PageResponse;
import com.campus.stationery.common.validation.IdParser;
import org.springframework.web.bind.annotation.*;
import org.springframework.util.MultiValueMap;

@RestController @RequestMapping("/api/admin/orders")
public class AdminOrderController {
    private final OrderService service;
    public AdminOrderController(OrderService service){this.service=service;}
    @GetMapping public PageResponse<OrderSummary> list(@RequestParam MultiValueMap<String,String> params){return service.adminList(AdminOrderQuery.from(params));}
    @GetMapping("/{id}") public AdminOrderDetail detail(@PathVariable String id){return service.adminDetail(IdParser.positive(id,"id"));}
    @PostMapping("/{id}/ship") public AdminOrderDetail ship(@PathVariable String id,@RequestBody EmptyOrderAction body){return service.ship(IdParser.positive(id,"id"));}
    @PostMapping("/{id}/cancel") public AdminOrderDetail cancel(@PathVariable String id,@RequestBody EmptyOrderAction body){return service.adminCancel(IdParser.positive(id,"id"));}
}
