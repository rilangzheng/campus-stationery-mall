package com.campus.stationery.catalog.mapper;

import com.campus.stationery.catalog.model.Category;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

// AI辅助初稿：方法名对应XML select的id。
@Mapper
public interface CategoryMapper {
    List<Category> findAll();
    Category findById(long id);
    Category lockById(long id);
    void insert(Category category);
    void update(Category category);
    int countProducts(long id);
    void delete(long id);
}
