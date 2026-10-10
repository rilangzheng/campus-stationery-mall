package com.campus.stationery.order.model;
import java.time.LocalDateTime;
public class NotificationRow {
    public Long id;
    public String type,status,recipient,lastError;
    public int attempts;
    public LocalDateTime nextAttemptAt,processingStartedAt,sentAt,updatedAt;
}
