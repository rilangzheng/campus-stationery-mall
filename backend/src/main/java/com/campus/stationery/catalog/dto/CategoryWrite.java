package com.campus.stationery.catalog.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.campus.stationery.common.validation.IdParser;

// 缺省与显式null分开处理：PATCH允许省略字段，但禁止null。
public class CategoryWrite {
    private String name;
    private Integer sortOrder;
    public String getName(){return name;}
    public Integer getSortOrder(){return sortOrder;}
    @JsonSetter(nulls=Nulls.FAIL) public void setName(String name){this.name=name.strip();}
    @JsonSetter(nulls=Nulls.FAIL) public void setSortOrder(Integer sortOrder){this.sortOrder=sortOrder;}
    public void validate(boolean creating){
        if(creating && name==null || !creating && name==null && sortOrder==null)throw IdParser.invalid("分类内容");
        if(name!=null && (name.isBlank() || name.codePointCount(0,name.length())>50))throw IdParser.invalid("name");
        if(sortOrder!=null && (sortOrder<0 || sortOrder>9999))throw IdParser.invalid("sortOrder");
    }
}
