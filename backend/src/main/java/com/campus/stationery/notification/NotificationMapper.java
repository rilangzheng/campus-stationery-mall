package com.campus.stationery.notification;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;
@Mapper
public interface NotificationMapper {
 @Select("SELECT id FROM email_notification WHERE status='PENDING' AND attempts<3 AND next_attempt_at<=#{now} ORDER BY id LIMIT 20") List<Long> due(LocalDateTime now);
 @Update("UPDATE email_notification SET status='PROCESSING',attempts=attempts+1,processing_started_at=#{now},processing_token=#{token},next_attempt_at=NULL,updated_at=#{now} WHERE id=#{id} AND status='PENDING' AND attempts<3 AND next_attempt_at<=#{now}") int claim(@Param("id") long id,@Param("now") LocalDateTime now,@Param("token") String token);
 @Select("SELECT * FROM email_notification WHERE id=#{id}") MailTask find(long id);
 @Update("UPDATE email_notification SET status=#{status},next_attempt_at=#{next},sent_at=#{sent},last_error=#{error},processing_started_at=NULL,processing_token=NULL,updated_at=#{now} WHERE id=#{id} AND status='PROCESSING' AND processing_token=#{token}") int finish(@Param("id") long id,@Param("token") String token,@Param("status") String status,@Param("next") LocalDateTime next,@Param("sent") LocalDateTime sent,@Param("error") String error,@Param("now") LocalDateTime now);
 @Update("UPDATE email_notification SET status=IF(attempts<3,'PENDING','FAILED'),next_attempt_at=IF(attempts<3,#{now},NULL),processing_started_at=NULL,processing_token=NULL,last_error='发送任务超时，请核对收件情况',updated_at=#{now} WHERE status='PROCESSING' AND processing_started_at<#{expiry}") int recover(@Param("now") LocalDateTime now,@Param("expiry") LocalDateTime expiry);
 @Update("UPDATE email_notification SET status='PENDING',attempts=0,next_attempt_at=#{now},processing_started_at=NULL,processing_token=NULL,updated_at=#{now} WHERE order_id=#{orderId} AND type='SHIPMENT' AND status='FAILED'") int retry(@Param("orderId") long orderId,@Param("now") LocalDateTime now);
}
