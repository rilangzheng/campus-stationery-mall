package com.campus.stationery.notification;
import java.time.LocalDateTime;
public class MailTask {
 public Long id,orderId; public String recipient,subject,body,status,processingToken; public int attempts;
 public LocalDateTime nextAttemptAt,processingStartedAt;
}
