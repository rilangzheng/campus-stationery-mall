package com.campus.stationery.notification;
import com.campus.stationery.order.mapper.OrderMapper;
import com.campus.stationery.order.dto.AdminOrderDetail;
import com.campus.stationery.common.exception.BusinessException;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
@Service
public class NotificationStore {
 private final NotificationMapper mapper; private final OrderMapper orders; private final Clock clock;
 public NotificationStore(NotificationMapper mapper,OrderMapper orders,Clock clock){this.mapper=mapper;this.orders=orders;this.clock=clock;}
 private LocalDateTime now(){return LocalDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);}
 @Transactional public void recover(){var now=now();mapper.recover(now,now.minusMinutes(5));}
 @Transactional(readOnly=true) public List<Long> due(){return mapper.due(now());}
 // 条件更新争抢任务；网络发送在事务之外，令牌防止过期工作者覆盖新结果。
 @Transactional public MailTask claim(long id){return mapper.claim(id,now(),UUID.randomUUID().toString())==1?mapper.find(id):null;}
 @Transactional public boolean finish(MailTask task,boolean success){var now=now();return mapper.finish(task.id,task.processingToken,success?"SENT":task.attempts<3?"PENDING":"FAILED",!success&&task.attempts<3?now.plusSeconds(60):null,success?now:null,success?null:"SMTP发送失败，请检查邮件服务配置后重试",now)==1;}
 @Transactional public AdminOrderDetail.Notification retry(long orderId){
  if(orders.findAdmin(orderId)==null)throw new BusinessException("RESOURCE_NOT_FOUND","订单不存在",HttpStatus.NOT_FOUND);
  if(mapper.retry(orderId,now())!=1){if(orders.notification(orderId)==null)throw new BusinessException("RESOURCE_NOT_FOUND","通知任务不存在",HttpStatus.NOT_FOUND);throw new BusinessException("NOTIFICATION_NOT_RETRYABLE","仅发送失败的任务可以重试",HttpStatus.CONFLICT);}
  var t=orders.notification(orderId);return new AdminOrderDetail.Notification(t.id.toString(),t.type,t.status,t.attempts,t.recipient,date(t.nextAttemptAt),date(t.processingStartedAt),date(t.sentAt),t.lastError,date(t.updatedAt));
 }
 private static OffsetDateTime date(LocalDateTime v){return v==null?null:v.atOffset(ZoneOffset.ofHours(8));}
}
