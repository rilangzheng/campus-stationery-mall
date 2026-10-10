package com.campus.stationery.notification;
import com.campus.stationery.order.dto.*;
import com.campus.stationery.common.validation.IdParser;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/admin/orders")
public class NotificationController {
 private final NotificationStore store;
 public NotificationController(NotificationStore store){this.store=store;}
 @PostMapping("/{id}/notification/retry") public AdminOrderDetail.Notification retry(@PathVariable String id,@RequestBody EmptyOrderAction body){return store.retry(IdParser.positive(id,"id"));}
}
