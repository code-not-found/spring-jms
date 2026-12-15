package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.core.JmsTemplate;

@SpringBootTest(properties = {"spring.activemq.broker-url=vm://localhost?broker.persistent=false",
    "spring.jms.template.receive-timeout=5s"})
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private JmsTemplate jmsTemplate;

  @Test
  void testOrderBecomesShipment() {
    sender.send("order-001");

    assertThat(jmsTemplate.receiveAndConvert(IntegrationConfig.SHIPPING_QUEUE))
        .isEqualTo("shipment for order-001");
  }

  @Test
  void testInvalidOrderIsDiscarded() {
    sender.send("no order");

    assertThat(jmsTemplate.receiveAndConvert(IntegrationConfig.INVALID_ORDER_QUEUE))
        .isEqualTo("no order");
  }
}
