package com.campus.stationery.catalog.service;

import com.campus.stationery.catalog.dto.CategoryResponse;
import com.campus.stationery.catalog.mapper.CategoryMapper;
import com.campus.stationery.common.response.ListResponse;
import org.springframework.stereotype.Service;
import java.time.ZoneOffset;
import com.campus.stationery.catalog.dto.CategoryWrite;
import com.campus.stationery.catalog.model.Category;
import com.campus.stationery.common.exception.BusinessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

// AI辅助初稿：响应转换与查询编排，不在Controller暴露数据库实体。
@Service
public class CategoryService {
    private final CategoryMapper mapper;
    public CategoryService(CategoryMapper mapper) { this.mapper = mapper; }
    public ListResponse<CategoryResponse> list() {
        return new ListResponse<>(mapper.findAll().stream().map(this::response).toList());
    }
    @Transactional public CategoryResponse create(CategoryWrite body){
        var category=new Category();category.setName(body.getName());category.setSortOrder(body.getSortOrder()==null?0:body.getSortOrder());
        try{mapper.insert(category);}catch(DuplicateKeyException ex){throw duplicate();}
        return response(mapper.findById(category.getId()));
    }
    @Transactional public CategoryResponse update(long id,CategoryWrite body){
        var category=required(id);
        if(body.getName()!=null)category.setName(body.getName());
        if(body.getSortOrder()!=null)category.setSortOrder(body.getSortOrder());
        try{mapper.update(category);}catch(DuplicateKeyException ex){throw duplicate();}
        return response(mapper.findById(id));
    }
    @Transactional public void delete(long id){
        required(id);
        if(mapper.countProducts(id)>0)throw notEmpty();
        // 外键是最终保护；即使有其他写入路径，也不能产生孤立商品。
        try{mapper.delete(id);}catch(DataIntegrityViolationException ex){throw notEmpty();}
    }
    private Category required(long id){
        var category=mapper.lockById(id);
        if(category==null)throw new BusinessException("RESOURCE_NOT_FOUND","分类不存在",HttpStatus.NOT_FOUND);
        return category;
    }
    private BusinessException duplicate(){return new BusinessException("CATEGORY_NAME_EXISTS","分类名称已存在",HttpStatus.CONFLICT);}
    private BusinessException notEmpty(){return new BusinessException("CATEGORY_NOT_EMPTY","分类下仍有商品，不能删除",HttpStatus.CONFLICT);}
    private CategoryResponse response(Category c){return new CategoryResponse(c.getId().toString(),c.getName(),c.getSortOrder(),c.getCreatedAt().atOffset(ZoneOffset.ofHours(8)),c.getUpdatedAt().atOffset(ZoneOffset.ofHours(8)));}
}
