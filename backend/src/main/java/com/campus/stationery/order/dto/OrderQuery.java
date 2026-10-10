package com.campus.stationery.order.dto;
import com.campus.stationery.common.validation.IdParser;
import java.util.Set;
import org.springframework.util.MultiValueMap;
public record OrderQuery(int page,int size,String status) {
    public static OrderQuery from(MultiValueMap<String,String> params){
        params.forEach((key,values)->{if(!Set.of("page","size","status").contains(key)||values.size()!=1)throw IdParser.invalid(key);});
        int page=number(params.getFirst("page"),1,Integer.MAX_VALUE,"page"),size=number(params.getFirst("size"),10,50,"size");
        String status=params.getFirst("status");
        if(status!=null&&!Set.of("PENDING_PAYMENT","PAID","SHIPPED","COMPLETED","CANCELLED").contains(status))throw IdParser.invalid("status");
        return new OrderQuery(page,size,status);
    }
    private static int number(String value,int fallback,int max,String field){if(value==null)return fallback;long number=IdParser.positive(value,field);if(number>max)throw IdParser.invalid(field);return (int)number;}
    public long offset(){return (page-1L)*size;}
}
