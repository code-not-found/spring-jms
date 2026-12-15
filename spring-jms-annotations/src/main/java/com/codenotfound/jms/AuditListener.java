package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.listener.MessageListenerContainer;
import org.springframework.stereotype.Component;

@Component
public class AuditListener {

  public static final String AUDIT_QUEUE = "audit.q";

  private static final String LISTENER_ID = "audit";

  private static final Logger LOGGER = LoggerFactory.getLogger(AuditListener.class);

  private final BlockingQueue<String> events = new LinkedBlockingQueue<>();

  private final JmsListenerEndpointRegistry registry;

  public AuditListener(JmsListenerEndpointRegistry registry) {
    this.registry = registry;
  }

  public BlockingQueue<String> getEvents() {
    return events;
  }

  // the id names the listener container, so we can find it in the registry
  @JmsListener(id = LISTENER_ID, destination = AUDIT_QUEUE)
  public void receiveEvent(String event) {
    LOGGER.info("received audit event='{}'", event);
    events.add(event);
  }

  public void start() {
    LOGGER.info("starting the audit listener");
    container().start();
  }

  public void stop() {
    LOGGER.info("stopping the audit listener");
    container().stop();
  }

  public boolean isRunning() {
    return container().isRunning();
  }

  private MessageListenerContainer container() {
    return registry.getListenerContainer(LISTENER_ID);
  }
}
