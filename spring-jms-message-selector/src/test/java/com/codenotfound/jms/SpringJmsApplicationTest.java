package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.jms.Message;
import jakarta.jms.TextMessage;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.TimeUnit;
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
  private OrderListener orderListener;

  @Autowired
  private JmsTemplate jmsTemplate;

  @Test
  void testLargeOrder() throws InterruptedException {
    sender.send("order-001", "BE", 2500);

    assertThat(orderListener.getLargeOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-001");
  }

  @Test
  void testBeneluxOrder() throws InterruptedException {
    sender.send("order-002", "NL", 25);

    assertThat(orderListener.getBeneluxOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-002");
  }

  @Test
  void testOtherOrder() throws InterruptedException {
    sender.send("order-003", "US", 25);

    assertThat(orderListener.getOtherOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-003");
  }

  @Test
  void testOrderWithoutAmountStaysOnQueue() throws Exception {
    // no amount property, so none of the selectors matches
    jmsTemplate.convertAndSend(OrderListener.ORDER_QUEUE, "order-004");

    assertThat(orderListener.getLargeOrders().poll(2, TimeUnit.SECONDS)).isNull();
    assertThat(orderListener.getBeneluxOrders()).isEmpty();
    assertThat(orderListener.getOtherOrders()).isEmpty();
    assertThat(browseOrders()).containsExactly("order-004");

    // a selector that matches takes the order off the queue
    Message message = jmsTemplate.receiveSelected(OrderListener.ORDER_QUEUE, "amount IS NULL");
    assertThat(((TextMessage) message).getText()).isEqualTo("order-004");
    assertThat(browseOrders()).isEmpty();
  }

  private List<String> browseOrders() {
    return jmsTemplate.browse(OrderListener.ORDER_QUEUE, (session, browser) -> {
      List<String> orders = new ArrayList<>();
      Enumeration<?> messages = browser.getEnumeration();
      while (messages.hasMoreElements()) {
        orders.add(((TextMessage) messages.nextElement()).getText());
      }
      return orders;
    });
  }
}
