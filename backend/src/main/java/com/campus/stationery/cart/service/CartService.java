package com.campus.stationery.cart.service;

import com.campus.stationery.cart.dto.*;
import com.campus.stationery.cart.model.CartRow;
import com.campus.stationery.cart.mapper.CartMapper;
import com.campus.stationery.catalog.model.*;
import com.campus.stationery.catalog.service.ProductService;
import com.campus.stationery.common.exception.BusinessException;
import com.campus.stationery.common.response.ListResponse;
import java.math.BigDecimal;
import java.time.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// AI辅助：购物车只保存意向，不占库存；写入锁顺序为当前用户→商品。
@Service
public class CartService {
    private final CartMapper mapper; private final Clock clock;
    public CartService(CartMapper mapper,Clock clock) {this.mapper=mapper;this.clock=clock;}
    public record AddResult(boolean created,CartItemResponse item) {}
    @Transactional(readOnly=true)
    public ListResponse<CartItemResponse> list(long userId) {
        return new ListResponse<>(mapper.list(userId).stream().map(row->response(row,row.getProduct())).toList());
    }
    @Transactional
    public AddResult add(long userId,long productId,int quantity) {
        lockOwner(userId);
        Product product=mapper.lockProduct(productId);
        if(product==null) throw missing();
        if(product.getStatus()!=ProductStatus.ON_SALE) throw new BusinessException("PRODUCT_UNAVAILABLE","商品已下架",HttpStatus.CONFLICT);
        var existing=mapper.findByProduct(userId,productId);
        int next=quantity+(existing==null?0:existing.getQuantity());
        if(next>99) throw new BusinessException("QUANTITY_LIMIT_EXCEEDED","同一商品购物车数量不能超过99",HttpStatus.CONFLICT);
        if(existing==null) mapper.insert(userId,productId,next,LocalDateTime.now(clock));
        else mapper.update(userId,existing.getId(),next,LocalDateTime.now(clock));
        return new AddResult(existing==null,response(mapper.findByProduct(userId,productId),product));
    }
    @Transactional
    public CartItemResponse update(long userId,long id,int quantity) {
        lockOwner(userId); var row=mapper.findById(userId,id); if(row==null) throw missing();
        var product=mapper.lockProduct(row.getProduct().getId()); if(product==null) throw missing();
        if(mapper.update(userId,id,quantity,LocalDateTime.now(clock))!=1) throw missing();
        return response(mapper.findById(userId,id),product);
    }
    @Transactional
    public void delete(long userId,long id) {lockOwner(userId);if(mapper.delete(userId,id)!=1) throw missing();}
    private void lockOwner(long userId) {if(mapper.lockUser(userId)==null) throw missing();}
    private static BusinessException missing() {return new BusinessException("RESOURCE_NOT_FOUND","商品或购物车项不存在",HttpStatus.NOT_FOUND);}
    private static CartItemResponse response(CartRow row,Product product) {
        String reason=product.getStatus()!=ProductStatus.ON_SALE?"商品已下架":product.getStock()<row.getQuantity()?"库存不足（当前剩余"+product.getStock()+"件）":null;
        String total=product.getPrice().multiply(BigDecimal.valueOf(row.getQuantity())).setScale(2).toPlainString();
        return new CartItemResponse(row.getId().toString(),row.getQuantity(),ProductService.response(product),reason==null,reason,total,
                row.getUpdatedAt().atOffset(ZoneOffset.ofHours(8)));
    }
}
