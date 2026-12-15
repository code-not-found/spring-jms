package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class Receiver {

  public static final String ORDER_QUEUE = "order.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(Receiver.class);

  private final BlockingQueue<Order> orders = new LinkedBlockingQueue<>();

  @JmsListener(destination = ORDER_QUEUE)
  public void receive(Order order) {
    LOGGER.info("received order='{}'", order);
    orders.add(order);
  }

  public BlockingQueue<Order> getOrders() {
    return orders;
  }
}
