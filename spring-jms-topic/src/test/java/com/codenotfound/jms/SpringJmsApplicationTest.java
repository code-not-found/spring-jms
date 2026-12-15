package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.listener.DefaultMessageListenerContainer;

@SpringBootTest(properties = {"spring.activemq.broker-url=vm://localhost?broker.persistent=false",
    "spring.jms.template.receive-timeout=2s"})
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private InvoiceListener invoiceListener;

  @Autowired
  private ShippingListener shippingListener;

  @Autowired
  private AuditListener auditListener;

  @Autowired
  private JmsTemplate jmsTemplate;

  @Autowired
  private JmsListenerEndpointRegistry registry;

  // a subscriber only receives what is published after it subscribed, and the listener
  // containers subscribe in the background: wait for them before publishing
  @BeforeEach
  void waitForSubscribers() {
    for (String listenerId : new String[] {"invoice", "shipping", "audit"}) {
      waitForSubscriber(listenerId);
    }
  }

  @Test
  void testEverySubscriberReceivesTheOrder() throws InterruptedException {
    sender.publish("order-001");

    assertThat(invoiceListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-001");
    assertThat(shippingListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-001");
    assertThat(auditListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-001");
  }

  @Test
  void testMessageWithoutSubscriberIsLost() {
    // nobody subscribed to this topic when the message is published
    jmsTemplate.convertAndSend("test.t", "order-002");

    // receive() subscribes now: too late for the message
    assertThat(jmsTemplate.receive("test.t")).isNull();
  }

  @Test
  void testOnlyDurableSubscriberReceivesMissedOrder() throws InterruptedException {
    disconnect("shipping");
    disconnect("audit");

    sender.publish("order-003");
    assertThat(invoiceListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-003");

    reconnect("shipping");
    reconnect("audit");

    // the broker kept the order for the durable subscription only
    assertThat(auditListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-003");
    assertThat(shippingListener.getOrders().poll(2, TimeUnit.SECONDS)).isNull();
  }

  // closes the consumer and the connection of a listener, like an application that stops
  private void disconnect(String listenerId) {
    container(listenerId).shutdown();
  }

  private void reconnect(String listenerId) {
    DefaultMessageListenerContainer container = container(listenerId);
    container.initialize();
    container.start();
    waitForSubscriber(listenerId);
  }

  private void waitForSubscriber(String listenerId) {
    await().atMost(Duration.ofSeconds(10)).until(container(listenerId)::isRegisteredWithDestination);
  }

  private DefaultMessageListenerContainer container(String listenerId) {
    return (DefaultMessageListenerContainer) registry.getListenerContainer(listenerId);
  }
}
