package com.codenotfound.jms;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsClient;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsClient jmsClient;

  public Sender(JmsClient jmsClient) {
    this.jmsClient = jmsClient;
  }

  public void send(String order, String country, int amount) {
    LOGGER.info("sending order='{}' with country='{}' and amount='{}'", order, country, amount);
    // the headers become JMS properties of the message, so a selector can use them
    jmsClient.destination(OrderListener.ORDER_QUEUE)
        .send(order, Map.of("country", country, "amount", amount));
  }
}
