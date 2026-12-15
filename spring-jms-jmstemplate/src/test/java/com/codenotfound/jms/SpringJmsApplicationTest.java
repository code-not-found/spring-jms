package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// vm:// starts an embedded broker inside the test JVM, so no broker needs to be running
@SpringBootTest(properties = "spring.activemq.broker-url=vm://localhost?broker.persistent=false")
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private ClientSender clientSender;

  @Test
  void testOrderStatusWithJmsTemplate() {
    String correlationId = sender.sendOrder("order-001");

    assertThat(sender.receiveOrderStatus(correlationId)).isEqualTo("Accepted");
  }

  @Test
  void testOrderStatusWithJmsClient() {
    String correlationId = clientSender.sendOrder("order-002");

    assertThat(clientSender.receiveOrderStatus(correlationId)).contains("Accepted");
  }

  @Test
  void testNoStatusWithinReceiveTimeout() {
    // nobody sends a status with this correlation ID
    assertThat(sender.receiveOrderStatus("unknown")).isNull();
  }
}
