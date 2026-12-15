package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "spring.activemq.broker-url=vm://localhost?broker.persistent=false")
class SpringJmsApplicationTest {

  @Autowired
  private OrderGateway orderGateway;

  @Test
  void testOrderIsAccepted() {
    assertThat(orderGateway.placeOrder("order-001")).isEqualTo("Accepted");
  }

  @Test
  void testInvalidOrderIsRejected() {
    assertThat(orderGateway.placeOrder("no order")).isEqualTo("Rejected");
  }
}
