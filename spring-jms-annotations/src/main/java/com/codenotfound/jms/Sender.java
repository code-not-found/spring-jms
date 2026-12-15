package com.codenotfound.jms;

import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsClient;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsClient jmsClient;

  public Sender(JmsClient jmsClient) {
    this.jmsClient = jmsClient;
  }

  public void sendOrder(String order, String priority) {
    LOGGER.info("sending order='{}' with priority='{}'", order, priority);
    jmsClient.destination(OrderListener.ORDER_QUEUE)
        .send(order, Map.of(JmsHeaders.CORRELATION_ID, order, "priority", priority));
  }

  public Optional<String> sendOrderAndReceiveStatus(String order) {
    LOGGER.info("sending order='{}' and waiting for the status", order);
    return jmsClient.destination(OrderListener.ORDER_QUEUE).sendAndReceive(order, String.class);
  }

  public void sendAuditEvent(String event) {
    LOGGER.info("sending audit event='{}'", event);
    jmsClient.destination(AuditListener.AUDIT_QUEUE).send(event);
  }
}
