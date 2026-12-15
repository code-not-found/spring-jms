package com.codenotfound.jms;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  public static final String STATUS_QUEUE = "status.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsTemplate jmsTemplate;

  public Sender(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  public String sendOrder(String orderNumber) {
    String correlationId = UUID.randomUUID().toString();
    LOGGER.info("sending order='{}' with correlationId='{}'", orderNumber, correlationId);

    // no destination: the message goes to the default destination of the template
    jmsTemplate.convertAndSend(orderNumber, message -> {
      message.setJMSCorrelationID(correlationId);
      return message;
    });

    return correlationId;
  }

  public String receiveOrderStatus(String correlationId) {
    // waits for the status with our correlation ID, at most the receive timeout
    String status = (String) jmsTemplate.receiveSelectedAndConvert(STATUS_QUEUE,
        "JMSCorrelationID = '" + correlationId + "'");
    LOGGER.info("received status='{}' for correlationId='{}'", status, correlationId);

    return status;
  }
}
