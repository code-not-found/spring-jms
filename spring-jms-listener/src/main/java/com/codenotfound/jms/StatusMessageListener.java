package com.codenotfound.jms;

import java.util.concurrent.CountDownLatch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageListener;
import jakarta.jms.TextMessage;

@Component
public class StatusMessageListener implements MessageListener {

  private static final Logger LOGGER = LoggerFactory.getLogger(StatusMessageListener.class);

  private final CountDownLatch latch = new CountDownLatch(1);

  public CountDownLatch getLatch() {
    return latch;
  }

  @Override
  public void onMessage(Message message) {
    if (message instanceof TextMessage textMessage) {
      try {
        // replace the line breaks, so a message can't add fake lines to the log
        String status = textMessage.getText().replaceAll("[\r\n]", "_");
        LOGGER.info("received status='{}'", status);
        latch.countDown();
      } catch (JMSException e) {
        LOGGER.error("unable to read the message text", e);
      }
    } else {
      LOGGER.error("received unsupported message type='{}'", message.getClass().getName());
    }
  }
}
