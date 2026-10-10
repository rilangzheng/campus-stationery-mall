package com.campus.stationery.notification;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.*;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.beans.factory.annotation.Value;
@Component @EnableScheduling
public class NotificationWorker {
 private final NotificationStore store; private final JavaMailSender mail; private final boolean enabled; private final String from;
 public NotificationWorker(NotificationStore store,JavaMailSender mail,@Value("${notifications.enabled:false}") boolean enabled,@Value("${notifications.from:campus@example.test}") String from){this.store=store;this.mail=mail;this.enabled=enabled;this.from=from;}
 @Scheduled(fixedDelayString="${notifications.scan-ms:30000}") public void tick(){if(enabled)runOnce();}
 public void runOnce(){
  store.recover();
  for(long id:store.due()){
   var task=store.claim(id);if(task==null)continue;boolean success=false;
   try{var message=new SimpleMailMessage();message.setFrom(from);message.setTo(task.recipient);message.setSubject(task.subject);message.setText(task.body);mail.send(message);success=true;}
   catch(Exception ex){/* 不记录SMTP原始异常，避免泄漏账号、地址或服务器配置。 */}
   store.finish(task,success);
  }
 }
}
