package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.TextMessage;
import java.util.concurrent.TimeUnit;
import org.apache.activemq.command.ActiveMQTextMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.support.converter.MessageConversionException;
import org.springframework.jms.support.converter.MessageConverter;

@SpringBootTest(properties = {"spring.activemq.broker-url=vm://localhost?broker.persistent=false",
    "spring.jms.template.receive-timeout=5s"})
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private Receiver receiver;

  @Autowired
  private JmsTemplate jmsTemplate;

  @Autowired
  private MessageConverter messageConverter;

  @Test
  void testReceiveOrder() throws InterruptedException {
    Order order = new Order("order-001", "rubber duck", 3);
    sender.send(order);

    assertThat(receiver.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo(order);
  }

  @Test
  void testOrderIsSentAsJson() throws JMSException {
    // a queue without listener, so we can receive the JMS message as it was sent
    jmsTemplate.convertAndSend("json.q", new Order("order-002", "rubber duck", 1));

    Message message = jmsTemplate.receive("json.q");
    assertThat(message).isInstanceOf(TextMessage.class);
    assertThat(((TextMessage) message).getText())
        .isEqualTo("{\"number\":\"order-002\",\"product\":\"rubber duck\",\"quantity\":1}");
    assertThat(message.getStringProperty(JmsConfig.TYPE_ID_PROPERTY)).isEqualTo("order");
  }

  @Test
  void testUnknownTypeIsRefused() throws JMSException {
    ActiveMQTextMessage message = new ActiveMQTextMessage();
    message.setText("{}");
    message.setStringProperty(JmsConfig.TYPE_ID_PROPERTY, "java.lang.ProcessBuilder");

    assertThatThrownBy(() -> messageConverter.fromMessage(message))
        .isInstanceOf(MessageConversionException.class)
        .hasMessage("The class 'java.lang.ProcessBuilder' is not in the trusted packages: []");
  }
}
