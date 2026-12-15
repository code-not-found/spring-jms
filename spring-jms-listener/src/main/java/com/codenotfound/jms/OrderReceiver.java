package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrderReceiver {

  public static final String ORDER_QUEUE = "order.q";
  public static final String STATUS1_QUEUE = "status1.q";
  public static final String STATUS2_QUEUE = "status2.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderReceiver.class);

  private final JmsTemplate jmsTemplate;

  public OrderReceiver(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  // no containerFactory: uses the jmsListenerContainerFactory of Spring Boot
  @JmsListener(id = "order", destination = ORDER_QUEUE)
  public void receiveOrder(String order) {
    LOGGER.info("received order='{}'", order);
    jmsTemplate.convertAndSend(STATUS1_QUEUE, "Accepted");
    jmsTemplate.convertAndSend(STATUS2_QUEUE, "Accepted");
  }
}
