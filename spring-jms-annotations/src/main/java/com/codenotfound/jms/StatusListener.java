package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@Component
public class StatusListener {

  private static final Logger LOGGER = LoggerFactory.getLogger(StatusListener.class);

  private final BlockingQueue<Message<String>> statuses = new LinkedBlockingQueue<>();

  public BlockingQueue<Message<String>> getStatuses() {
    return statuses;
  }

  @JmsListener(destination = OrderListener.STATUS_QUEUE)
  public void receiveStatus(Message<String> status) {
    LOGGER.info("received status='{}' with correlationId='{}'", status.getPayload(),
        status.getHeaders().get(JmsHeaders.CORRELATION_ID));
    statuses.add(status);
  }
}
