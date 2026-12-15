package com.codenotfound.jms;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsClient;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.stereotype.Component;

@Component
public class ClientSender {

  public static final String ORDER_QUEUE = "order.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(ClientSender.class);

  private final JmsClient jmsClient;

  public ClientSender(JmsClient jmsClient) {
    this.jmsClient = jmsClient;
  }

  public String sendOrder(String orderNumber) {
    String correlationId = UUID.randomUUID().toString();
    LOGGER.info("sending order='{}' with correlationId='{}'", orderNumber, correlationId);

    jmsClient.destination(ORDER_QUEUE)
        .send(orderNumber, Map.of(JmsHeaders.CORRELATION_ID, correlationId));

    return correlationId;
  }

  public Optional<String> receiveOrderStatus(String correlationId) {
    Optional<String> status = jmsClient.destination(Sender.STATUS_QUEUE)
        .receive("JMSCorrelationID = '" + correlationId + "'", String.class);
    LOGGER.info("received status='{}' for correlationId='{}'", status.orElse(null),
        correlationId);

    return status;
  }
}
