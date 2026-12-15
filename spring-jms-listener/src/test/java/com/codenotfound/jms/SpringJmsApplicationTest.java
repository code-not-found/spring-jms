package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.listener.DefaultMessageListenerContainer;
import org.springframework.jms.listener.SimpleMessageListenerContainer;

// vm:// starts an embedded broker inside the test JVM, so no broker needs to be running
@SpringBootTest(properties = "spring.activemq.broker-url=vm://localhost?broker.persistent=false")
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private StatusReceiver statusReceiver;

  @Autowired
  private StatusMessageListener statusMessageListener;

  @Autowired
  private JmsListenerEndpointRegistry registry;

  @Test
  void testReceiveStatuses() throws Exception {
    sender.sendOrder("order-001");

    assertThat(statusReceiver.getLatch().await(10, TimeUnit.SECONDS)).isTrue();
    assertThat(statusMessageListener.getLatch().await(10, TimeUnit.SECONDS)).isTrue();
  }

  @Test
  void testListenerContainers() {
    assertThat(registry.getListenerContainer("order"))
        .isInstanceOfSatisfying(DefaultMessageListenerContainer.class, container -> {
          assertThat(container.getConcurrentConsumers()).isEqualTo(3);
          assertThat(container.getMaxConcurrentConsumers()).isEqualTo(10);
        });
    assertThat(registry.getListenerContainer("status1"))
        .isInstanceOf(SimpleMessageListenerContainer.class);
    assertThat(registry.getListenerContainer("status2"))
        .isInstanceOf(DefaultMessageListenerContainer.class);
  }
}
