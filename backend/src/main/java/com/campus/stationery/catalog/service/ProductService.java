package com.campus.stationery.catalog.service;

import com.campus.stationery.catalog.dto.ProductQuery;
import com.campus.stationery.catalog.dto.ProductResponse;
import com.campus.stationery.catalog.mapper.ProductMapper;
import com.campus.stationery.catalog.model.Product;
import com.campus.stationery.common.exception.BusinessException;
import com.campus.stationery.common.response.PageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.ZoneOffset;

// AI辅助初稿：只读事务让COUNT和分页数据在MySQL事务快照中一致。
@Service
public class ProductService {
    private final ProductMapper mapper;
    public ProductService(ProductMapper mapper) { this.mapper = mapper; }
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(ProductQuery query) {
        String pattern = query.keywordPattern();
        long total = mapper.countListed(query.categoryId(), pattern);
        var items = mapper.findListed(query.categoryId(), pattern, query.offset(), query.size())
                .stream().map(ProductService::response).toList();
        return new PageResponse<>(items, total, query.page(), query.size());
    }
    public ProductResponse detail(long id) {
        Product product = mapper.findListedById(id);
        if (product == null) throw new BusinessException("RESOURCE_NOT_FOUND", "商品不存在或已下架", HttpStatus.NOT_FOUND);
        return response(product);
    }
    private static ProductResponse response(Product p) {
        return new ProductResponse(p.getId().toString(), p.getCategoryId().toString(), p.getCategoryName(),
                p.getName(), p.getSpecification(), p.getDescription(), p.getImagePath(),
                p.getPrice().setScale(2).toPlainString(), p.getStock(), p.getStatus().name(),
                p.getCreatedAt().atOffset(ZoneOffset.ofHours(8)), p.getUpdatedAt().atOffset(ZoneOffset.ofHours(8)));
    }
}
