package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import jakarta.jms.TextMessage;

@Component
public class Receiver {

  private static final Logger LOGGER = LoggerFactory.getLogger(Receiver.class);

  private final JmsTemplate jmsTemplate;

  public Receiver(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  @JmsListener(destination = "${spring.jms.template.default-destination}")
  public void receiveOrder(String orderNumber,
      @Header(JmsHeaders.CORRELATION_ID) String correlationId) {
    LOGGER.info("received order='{}' with correlationId='{}'", orderNumber, correlationId);

    jmsTemplate.send(Sender.STATUS_QUEUE, session -> {
      TextMessage status = session.createTextMessage("Accepted");
      status.setJMSCorrelationID(correlationId);
      return status;
    });
    LOGGER.info("sent status='Accepted' for correlationId='{}'", correlationId);
  }
}
