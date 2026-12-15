package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class AuditListener {

  private static final Logger LOGGER = LoggerFactory.getLogger(AuditListener.class);

  private final BlockingQueue<String> orders = new LinkedBlockingQueue<>();

  @JmsListener(id = "audit", destination = Sender.ORDER_TOPIC,
      containerFactory = "durableJmsListenerContainerFactory", subscription = "audit")
  public void receiveOrder(String order) {
    LOGGER.info("received order='{}' for audit", order);
    orders.add(order);
  }

  public BlockingQueue<String> getOrders() {
    return orders;
  }
}
