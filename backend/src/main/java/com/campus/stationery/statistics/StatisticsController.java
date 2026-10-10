package com.campus.stationery.statistics;
import com.campus.stationery.order.dto.AdminOrderQuery;
import com.campus.stationery.common.validation.IdParser;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/admin/statistics")
public class StatisticsController {
 private final StatisticsMapper mapper;
 public StatisticsController(StatisticsMapper mapper){this.mapper=mapper;}
 public record SalesReport(String startDate,String endDate,long paidOrderCount,String salesAmount,List<Ranking> productRanking){}
 public record Ranking(String productId,String productName,String specification,long quantity,String salesAmount){}
 @GetMapping("/sales") @Transactional(readOnly=true)
 public SalesReport sales(@RequestParam MultiValueMap<String,String> params){
  params.keySet().forEach(k->{if(!Set.of("startDate","endDate").contains(k))throw IdParser.invalid(k);});
  var q=AdminOrderQuery.from(params);if(q.start()==null)throw IdParser.invalid("日期范围");
  var total=mapper.total(q);var ranking=mapper.ranking(q).stream().map(x->new Ranking(Long.toString(x.productId()),x.productName(),x.specification(),x.quantity(),money(x.salesAmount()))).toList();
  return new SalesReport(params.getFirst("startDate"),params.getFirst("endDate"),total.paidOrderCount(),money(total.salesAmount()),ranking);
 }
 private static String money(BigDecimal value){return value.setScale(2).toPlainString();}
}
