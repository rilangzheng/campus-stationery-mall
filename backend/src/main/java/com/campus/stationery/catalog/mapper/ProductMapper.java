package com.campus.stationery.catalog.mapper;

import com.campus.stationery.catalog.model.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

// AI辅助初稿：所有查询值都绑定参数，不拼接原始用户输入。
@Mapper
public interface ProductMapper {
    long countListed(@Param("categoryId") Long categoryId, @Param("pattern") String pattern);
    List<Product> findListed(@Param("categoryId") Long categoryId, @Param("pattern") String pattern,
                             @Param("offset") long offset, @Param("size") int size);
    Product findListedById(@Param("id") long id);
    long countAll(@Param("categoryId") Long categoryId,@Param("pattern") String pattern,@Param("status") com.campus.stationery.catalog.model.ProductStatus status);
    List<Product> findAll(@Param("categoryId") Long categoryId,@Param("pattern") String pattern,@Param("status") com.campus.stationery.catalog.model.ProductStatus status,@Param("offset") long offset,@Param("size") int size);
    Product findById(long id);
    Product lockById(long id);
    void insert(Product product);
    void update(Product product);
    long orderReferences(long id);
    int deleteCartRows(long id);
    int delete(long id);
}
