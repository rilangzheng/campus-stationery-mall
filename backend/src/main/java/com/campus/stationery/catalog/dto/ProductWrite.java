package com.campus.stationery.catalog.dto;
import com.fasterxml.jackson.annotation.*;
import com.campus.stationery.catalog.model.*;
import com.campus.stationery.common.validation.IdParser;
import java.math.BigDecimal;

// 显式null只允许imagePath；字段缺省表示PATCH保留原值。
public class ProductWrite {
    private String categoryId,name,specification,description,price,imagePath;
    private Integer stock,expectedStock;private ProductStatus status;private boolean imageProvided;
    public String getCategoryId(){return categoryId;} public String getName(){return name;}
    public String getSpecification(){return specification;} public String getDescription(){return description;}
    public String getPrice(){return price;} public Integer getStock(){return stock;}
    public Integer getExpectedStock(){return expectedStock;} public ProductStatus getStatus(){return status;}
    public String getImagePath(){return imagePath;}
    @JsonSetter(nulls=Nulls.FAIL) public void setCategoryId(String value){categoryId=value;}
    @JsonSetter(nulls=Nulls.FAIL) public void setName(String value){name=value.strip();}
    @JsonSetter(nulls=Nulls.FAIL) public void setSpecification(String value){specification=value.strip();}
    @JsonSetter(nulls=Nulls.FAIL) public void setDescription(String value){description=value;}
    @JsonSetter(nulls=Nulls.FAIL) public void setPrice(String value){price=value;}
    @JsonSetter(nulls=Nulls.FAIL) public void setStock(Integer value){stock=value;}
    @JsonSetter(nulls=Nulls.FAIL) public void setExpectedStock(Integer value){expectedStock=value;}
    @JsonSetter(nulls=Nulls.FAIL) public void setStatus(ProductStatus value){status=value;}
    public void setImagePath(String value){imageProvided=true;imagePath=value;}
    public void validate(boolean creating){
        if(creating && (categoryId==null || name==null || specification==null || price==null))throw IdParser.invalid("商品必填字段");
        if(!creating && categoryId==null && name==null && specification==null && description==null && price==null && stock==null && status==null && !imageProvided)throw IdParser.invalid("商品内容");
        if(categoryId!=null)IdParser.positive(categoryId,"categoryId");
        text(name,100,"name",true);text(specification,100,"specification",true);text(description,5000,"description",false);
        if(price!=null){
            if(!price.matches("(?:0|[1-9][0-9]{0,7})(?:\\.[0-9]{1,2})?") || new BigDecimal(price).signum()<=0)throw IdParser.invalid("price");
        }
        if(stock!=null && (stock<0 || stock>1000000) || expectedStock!=null && (expectedStock<0 || expectedStock>1000000))throw IdParser.invalid("stock");
        if(creating && expectedStock!=null || !creating && ((stock!=null)!=(expectedStock!=null)))throw IdParser.invalid("expectedStock");
        if(imagePath!=null && !imagePath.matches("/media/products/[0-9a-f]{32}\\.(png|jpg)"))throw IdParser.invalid("imagePath");
    }
    private void text(String value,int max,String field,boolean required){if(value!=null && (required && value.isBlank() || value.codePointCount(0,value.length())>max))throw IdParser.invalid(field);}
    public void apply(Product p){
        if(categoryId!=null)p.setCategoryId(IdParser.positive(categoryId,"categoryId"));
        if(name!=null)p.setName(name);if(specification!=null)p.setSpecification(specification);
        if(description!=null)p.setDescription(description);if(price!=null)p.setPrice(new BigDecimal(price).setScale(2));
        if(stock!=null)p.setStock(stock);if(status!=null)p.setStatus(status);if(imageProvided)p.setImagePath(imagePath);
    }
}
