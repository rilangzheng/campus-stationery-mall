package com.campus.stationery.order;
import com.campus.stationery.notification.*;
import com.campus.stationery.order.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class NotificationWorkerTest {
 @Autowired MockMvc mvc;@Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;@Autowired OrderService orders;@Autowired NotificationWorker worker;@Autowired NotificationStore store;
 @MockitoBean JavaMailSender mail;
 long prepare() throws Exception{var f=new OrderLifecycleTest();f.mvc=mvc;f.jdbc=jdbc;f.json=json;f.setup();long id=Long.parseLong(f.create().get("id").asText());f.action(""+id,"mock-payment",200);orders.ship(id);return jdbc.queryForObject("SELECT id FROM email_notification WHERE order_id=?",Long.class,id);}
 @Test void successContainsSnapshotAndQueryHint() throws Exception{long id=prepare();worker.runOnce();var task=jdbc.queryForMap("SELECT * FROM email_notification WHERE id=?",id);assertEquals("SENT",task.get("status"));assertEquals(1,task.get("attempts"));assertNotNull(task.get("sent_at"));assertTrue(task.get("body").toString().contains("我的订单"));assertTrue(task.get("body").toString().contains("发货时间"));verify(mail).send(any(SimpleMailMessage.class));}
 @Test void threeFailuresAreSanitizedAndDoNotUndoShipment() throws Exception{long id=prepare();doThrow(new MailSendException("secret-password=unsafe")).when(mail).send(any(SimpleMailMessage.class));for(int i=1;i<=3;i++){worker.runOnce();var task=jdbc.queryForMap("SELECT * FROM email_notification WHERE id=?",id);assertEquals(i,task.get("attempts"));assertEquals(i<3?"PENDING":"FAILED",task.get("status"));assertFalse(task.get("last_error").toString().contains("unsafe"));if(i<3){assertNotNull(task.get("next_attempt_at"));jdbc.update("UPDATE email_notification SET next_attempt_at=DATE_SUB(NOW(3),INTERVAL 1 SECOND) WHERE id=?",id);}}assertEquals("SHIPPED",jdbc.queryForObject("SELECT o.status FROM orders o JOIN email_notification n ON n.order_id=o.id WHERE n.id=?",String.class,id));}
 @Test void expiredClaimCannotOverwriteNewClaim() throws Exception{long id=prepare();var old=store.claim(id);assertNotNull(old);assertNull(store.claim(id));jdbc.update("UPDATE email_notification SET processing_started_at=DATE_SUB(NOW(3),INTERVAL 6 MINUTE) WHERE id=?",id);store.recover();var fresh=store.claim(id);assertNotNull(fresh);assertNotEquals(old.processingToken,fresh.processingToken);assertFalse(store.finish(old,true));assertTrue(store.finish(fresh,true));assertEquals("SENT",jdbc.queryForObject("SELECT status FROM email_notification WHERE id=?",String.class,id));}
 @Test void expiredFinalAttemptBecomesFailed() throws Exception{long id=prepare();store.claim(id);jdbc.update("UPDATE email_notification SET attempts=3,processing_started_at=DATE_SUB(NOW(3),INTERVAL 6 MINUTE) WHERE id=?",id);store.recover();assertEquals("FAILED",jdbc.queryForObject("SELECT status FROM email_notification WHERE id=?",String.class,id));assertNull(store.claim(id));}
}
