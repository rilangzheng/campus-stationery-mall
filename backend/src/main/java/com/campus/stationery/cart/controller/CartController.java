package com.campus.stationery.cart.controller;
import com.campus.stationery.auth.model.AppPrincipal;
import com.campus.stationery.cart.dto.*;
import com.campus.stationery.cart.service.CartService;
import com.campus.stationery.common.response.ListResponse;
import com.campus.stationery.common.validation.IdParser;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

// AI辅助：身份只取认证Principal，不能由请求选择用户。
@RestController @RequestMapping("/api/cart/items")
public class CartController {
    private final CartService service;
    public CartController(CartService service) {this.service=service;}
    @GetMapping public ListResponse<CartItemResponse> list(@AuthenticationPrincipal AppPrincipal user) {return service.list(user.id());}
    @PostMapping public ResponseEntity<CartItemResponse> add(@AuthenticationPrincipal AppPrincipal user,@Valid @RequestBody AddCartRequest input) {
        var result=service.add(user.id(),IdParser.positive(input.productId(),"productId"),input.quantity());
        return ResponseEntity.status(result.created()?HttpStatus.CREATED:HttpStatus.OK).body(result.item());
    }
    @PatchMapping("/{id}") public CartItemResponse update(@AuthenticationPrincipal AppPrincipal user,@PathVariable String id,@Valid @RequestBody QuantityRequest input) {
        return service.update(user.id(),IdParser.positive(id,"id"),input.quantity());
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AppPrincipal user,@PathVariable String id) {service.delete(user.id(),IdParser.positive(id,"id"));}
}
