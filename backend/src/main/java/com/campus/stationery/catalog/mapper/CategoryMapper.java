package com.campus.stationery.catalog.mapper;

import com.campus.stationery.catalog.model.Category;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

// AI辅助初稿：方法名对应XML select的id。
@Mapper
public interface CategoryMapper {
    List<Category> findAll();
}
