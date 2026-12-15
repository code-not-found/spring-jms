package com.codenotfound.jms;

import java.util.concurrent.CountDownLatch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class StatusReceiver {

  private static final Logger LOGGER = LoggerFactory.getLogger(StatusReceiver.class);

  private final CountDownLatch latch = new CountDownLatch(1);

  public CountDownLatch getLatch() {
    return latch;
  }

  @JmsListener(id = "status1", destination = OrderReceiver.STATUS1_QUEUE,
      containerFactory = "simpleJmsListenerContainerFactory")
  public void receiveStatus(String status) {
    LOGGER.info("received status='{}'", status);
    latch.countDown();
  }
}
