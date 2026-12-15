package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.activemq.autoconfigure.ActiveMQConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.junit.jupiter.Testcontainers;

// Spring Boot ignores compose.yaml in tests unless we ask for it
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
// skip the test instead of failing it when Docker isn't available
@Testcontainers(disabledWithoutDocker = true)
class DockerComposeTest {

  @Autowired
  private ActiveMQConnectionDetails connectionDetails;

  @Autowired
  private Sender sender;

  @Autowired
  private Receiver receiver;

  @Test
  void testReceiveUsingBrokerOfComposeFile() throws Exception {
    // the broker in the container (tcp://127.0.0.1:<mapped port>), not the one of application.yml
    assertThat(connectionDetails.getBrokerUrl()).isNotEqualTo("tcp://localhost:61616");

    sender.send("Hello Spring JMS ActiveMQ in Docker!");

    assertThat(receiver.getLatch().await(10, TimeUnit.SECONDS)).isTrue();
  }
}
