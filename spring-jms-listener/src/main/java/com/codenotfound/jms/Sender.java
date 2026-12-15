package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsTemplate jmsTemplate;

  public Sender(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  public void sendOrder(String order) {
    LOGGER.info("sending order='{}'", order);
    jmsTemplate.convertAndSend(OrderReceiver.ORDER_QUEUE, order);
  }
}
