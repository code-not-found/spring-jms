package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class ShippingListener {

  private static final Logger LOGGER = LoggerFactory.getLogger(ShippingListener.class);

  private final BlockingQueue<String> orders = new LinkedBlockingQueue<>();

  @JmsListener(id = "shipping", destination = Sender.ORDER_TOPIC)
  public void receiveOrder(String order) {
    LOGGER.info("received order='{}' for shipping", order);
    orders.add(order);
  }

  public BlockingQueue<String> getOrders() {
    return orders;
  }
}
