package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Component;

@Component
public class OrderListener {

  public static final String ORDER_QUEUE = "order.q";
  public static final String STATUS_QUEUE = "status.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderListener.class);

  @JmsListener(id = "order", destination = ORDER_QUEUE, concurrency = "1-5")
  @SendTo(STATUS_QUEUE)
  public String receiveOrder(@Payload String order,
      @Header(JmsHeaders.MESSAGE_ID) String messageId,
      @Header(name = "priority", defaultValue = "normal") String priority) {
    LOGGER.info("received order='{}' with messageId='{}' and priority='{}'", order, messageId,
        priority);
    return "Accepted";
  }
}
