package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class OrderListener {

  public static final String ORDER_QUEUE = "order.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderListener.class);

  private final BlockingQueue<String> largeOrders = new LinkedBlockingQueue<>();
  private final BlockingQueue<String> beneluxOrders = new LinkedBlockingQueue<>();
  private final BlockingQueue<String> otherOrders = new LinkedBlockingQueue<>();

  @JmsListener(destination = ORDER_QUEUE, selector = "amount >= 1000")
  public void receiveLargeOrder(String order) {
    LOGGER.info("received large order='{}'", order);
    largeOrders.add(order);
  }

  @JmsListener(destination = ORDER_QUEUE,
      selector = "amount < 1000 AND country IN ('BE', 'NL', 'LU')")
  public void receiveBeneluxOrder(String order) {
    LOGGER.info("received Benelux order='{}'", order);
    beneluxOrders.add(order);
  }

  @JmsListener(destination = ORDER_QUEUE,
      selector = "amount < 1000 AND country NOT IN ('BE', 'NL', 'LU')")
  public void receiveOtherOrder(String order) {
    LOGGER.info("received other order='{}'", order);
    otherOrders.add(order);
  }

  public BlockingQueue<String> getLargeOrders() {
    return largeOrders;
  }

  public BlockingQueue<String> getBeneluxOrders() {
    return beneluxOrders;
  }

  public BlockingQueue<String> getOtherOrders() {
    return otherOrders;
  }
}
