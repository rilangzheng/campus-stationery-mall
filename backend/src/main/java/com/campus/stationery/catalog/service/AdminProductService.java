package com.campus.stationery.catalog.service;
import com.campus.stationery.catalog.dto.*;
import com.campus.stationery.catalog.model.*;
import com.campus.stationery.catalog.mapper.*;
import com.campus.stationery.common.exception.BusinessException;
import com.campus.stationery.common.response.PageResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminProductService {
    private final ProductMapper products;private final CategoryMapper categories;
    private final ProductImageStorage images;
    public AdminProductService(ProductMapper products,CategoryMapper categories,ProductImageStorage images){this.products=products;this.categories=categories;this.images=images;}
    @Transactional(readOnly=true) public PageResponse<ProductResponse> list(AdminProductQuery query){
        var q=query.product();long total=products.countAll(q.categoryId(),q.keywordPattern(),query.status());
        var rows=products.findAll(q.categoryId(),q.keywordPattern(),query.status(),q.offset(),q.size()).stream().map(ProductService::response).toList();
        return new PageResponse<>(rows,total,q.page(),q.size());
    }
    public ProductResponse detail(long id){var product=products.findById(id);if(product==null)throw missing("商品");return ProductService.response(product);}
    @Transactional public ProductResponse create(ProductWrite body){
        images.requireUploaded(body.getImagePath());
        var product=new Product();product.setDescription("");product.setStock(0);product.setStatus(ProductStatus.OFF_SALE);body.apply(product);
        category(product.getCategoryId());
        try{products.insert(product);}catch(DataIntegrityViolationException ex){throw missing("分类");}
        return detail(product.getId());
    }
    @Transactional public ProductResponse update(long id,ProductWrite body){
        // 与下单/取消使用同一商品行锁；读取最新值后再判断页面原库存。
        var product=products.lockById(id);if(product==null)throw missing("商品");
        if(body.getStock()!=null && !product.getStock().equals(body.getExpectedStock()))throw new BusinessException("STOCK_CHANGED","库存已发生变化，请重新读取商品后调整",HttpStatus.CONFLICT);
        images.requireUploaded(body.getImagePath());body.apply(product);if(body.getCategoryId()!=null)category(product.getCategoryId());
        try{products.update(product);}catch(DataIntegrityViolationException ex){throw missing("分类");}
        return detail(id);
    }
    private void category(long id){if(categories.findById(id)==null)throw missing("分类");}
    @Transactional public void delete(long id){
        if(products.lockById(id)==null)throw missing("商品");
        if(products.orderReferences(id)>0)throw new BusinessException("PRODUCT_IN_USE","商品已被订单引用，请改用下架",HttpStatus.CONFLICT);
        products.deleteCartRows(id);products.delete(id);
    }
    private BusinessException missing(String resource){return new BusinessException("RESOURCE_NOT_FOUND",resource+"不存在",HttpStatus.NOT_FOUND);}
}
