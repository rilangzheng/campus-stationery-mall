package com.campus.stationery.order.dto;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.time.OffsetDateTime;
import com.campus.stationery.auth.dto.UserResponse;
public record AdminOrderDetail(@JsonUnwrapped OrderDetail order,UserResponse customer,Notification notification){
    public record Notification(String id,String type,String status,int attempts,String recipient,OffsetDateTime nextAttemptAt,OffsetDateTime processingStartedAt,OffsetDateTime sentAt,String lastError,OffsetDateTime updatedAt){}
}
