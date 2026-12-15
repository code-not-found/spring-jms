package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.listener.DefaultMessageListenerContainer;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.messaging.Message;

// vm:// starts an embedded broker inside the test JVM, so no broker needs to be running
@SpringBootTest(properties = "spring.activemq.broker-url=vm://localhost?broker.persistent=false")
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private StatusListener statusListener;

  @Autowired
  private AuditListener auditListener;

  @Autowired
  private JmsListenerEndpointRegistry registry;

  @Test
  void testReplyIsSentToSendToQueue() throws Exception {
    sender.sendOrder("order-001", "high");

    Message<String> status = statusListener.getStatuses().poll(10, TimeUnit.SECONDS);
    assertThat(status).isNotNull();
    assertThat(status.getPayload()).isEqualTo("Accepted");
    assertThat(status.getHeaders()).containsEntry(JmsHeaders.CORRELATION_ID, "order-001");
  }

  @Test
  void testReplyIsSentToReplyToQueue() throws Exception {
    assertThat(sender.sendOrderAndReceiveStatus("order-002")).contains("Accepted");

    // the reply went to the JMSReplyTo queue instead of the @SendTo queue
    assertThat(statusListener.getStatuses().poll(1, TimeUnit.SECONDS)).isNull();
  }

  @Test
  void testConcurrency() {
    assertThat(registry.getListenerContainer("order"))
        .isInstanceOfSatisfying(DefaultMessageListenerContainer.class, container -> {
          assertThat(container.getConcurrentConsumers()).isEqualTo(1);
          assertThat(container.getMaxConcurrentConsumers()).isEqualTo(5);
        });
  }

  @Test
  void testStopAndStartListener() throws Exception {
    auditListener.stop();
    assertThat(auditListener.isRunning()).isFalse();

    sender.sendAuditEvent("order-003 shipped");
    // the event waits on the queue while the listener is stopped
    assertThat(auditListener.getEvents().poll(2, TimeUnit.SECONDS)).isNull();

    auditListener.start();
    assertThat(auditListener.isRunning()).isTrue();
    assertThat(auditListener.getEvents().poll(10, TimeUnit.SECONDS))
        .isEqualTo("order-003 shipped");
  }
}
