package com.campus.stationery.catalog.dto;
import com.campus.stationery.catalog.model.ProductStatus;
import com.campus.stationery.common.validation.IdParser;
import org.springframework.util.*;

public record AdminProductQuery(ProductQuery product,ProductStatus status){
    public static AdminProductQuery from(MultiValueMap<String,String> params){
        var copy=new LinkedMultiValueMap<String,String>(params);ProductStatus status=null;
        if(copy.containsKey("status")){
            if(copy.get("status").size()!=1)throw IdParser.invalid("status");
            try{status=ProductStatus.valueOf(copy.getFirst("status"));}catch(IllegalArgumentException ex){throw IdParser.invalid("status");}
            copy.remove("status");
        }
        return new AdminProductQuery(ProductQuery.from(copy),status);
    }
}
