package com.campus.stationery.order.dto;
import com.campus.stationery.common.validation.IdParser;
import java.time.*;
import java.util.Set;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

public record AdminOrderQuery(int page,int size,String status,String orderNo,LocalDateTime start,LocalDateTime end) {
    public static AdminOrderQuery from(MultiValueMap<String,String> params){
        var paging=new LinkedMultiValueMap<String,String>();
        params.forEach((key,values)->{
            if(!Set.of("page","size","status","orderNo","startDate","endDate").contains(key)||values.size()!=1)throw IdParser.invalid(key);
            if(Set.of("page","size","status").contains(key))paging.put(key,values);
        });
        var query=OrderQuery.from(paging);String no=params.getFirst("orderNo"),a=params.getFirst("startDate"),b=params.getFirst("endDate");
        if(no!=null&&!no.matches("[0-9a-f]{32}"))throw IdParser.invalid("orderNo");
        LocalDateTime start=null,end=null;
        if(a!=null||b!=null){
            if(a==null||b==null||!a.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")||!b.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw IdParser.invalid("日期范围");
            try{var first=LocalDate.parse(a);var last=LocalDate.parse(b);if(first.getYear()<1000||last.getYear()>9998||first.isAfter(last))throw IdParser.invalid("日期范围");start=first.atStartOfDay();end=last.plusDays(1).atStartOfDay();}
            catch(DateTimeException ex){throw IdParser.invalid("日期范围");}
        }
        return new AdminOrderQuery(query.page(),query.size(),query.status(),no,start,end);
    }
    public long offset(){return (page-1L)*size;}
}
