package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// vm:// starts an embedded broker inside the test JVM, so no broker needs to be running
@SpringBootTest(properties = "spring.activemq.broker-url=vm://localhost?broker.persistent=false")
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private Receiver receiver;

  @Test
  void testReceive() throws Exception {
    sender.send("Hello Spring JMS ActiveMQ!");

    assertThat(receiver.getLatch().await(10, TimeUnit.SECONDS)).isTrue();
  }
}
