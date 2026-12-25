# Spring JMS Integration Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-integration/)._

This guide walks you through connecting JMS to an application with [Spring Integration](https://docs.spring.io/spring-integration/reference/). You write a flow that receives orders from a queue, filters and transforms them, and sends the result to another queue, with the JMS channel adapters and the Java DSL of Spring Integration.

## What You Will Build

You will build an application with an integration flow between three queues: valid orders from `order.q` become shipments on `shipping.q`, invalid orders go to `invalid-order.q`. An automated test sends a valid and an invalid order, and checks where each ends up.

## What You Need

* About 7 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker.

This tutorial builds on the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md). If you haven't read it yet, start there: it explains the project setup and the embedded broker of the test.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## What Is Spring Integration?

Spring Integration implements the [Enterprise Integration Patterns](https://www.enterpriseintegrationpatterns.com/): building blocks to move messages between systems and through an application. A *flow* is a chain of *endpoints* connected by *channels*. Each endpoint does one thing with a message: a filter drops messages, a transformer changes them, a router picks the next channel, and so on.

*Channel adapters* connect a flow to the outside world, in one direction: an inbound adapter receives from a system and starts a flow, an outbound adapter ends a flow by sending to a system. The [JMS support](https://docs.spring.io/spring-integration/reference/jms.html) of Spring Integration has adapters for queues and topics, and also gateways for request and reply, which the [Spring JMS Integration Gateway Example](../spring-jms-integration-gateway/README.md) shows.

Our flow uses four kinds of endpoints:

```mermaid
flowchart TD
    Q1[(order.q)] --> IN["inbound channel adapter"]
    IN --> F{"filter:<br/>starts with 'order-'?"}
    F -- yes --> T["transformer:<br/>'shipment for ' + order"]
    T --> OUT1["outbound channel adapter"]
    OUT1 --> Q2[(shipping.q)]
    F -- "no: discard flow" --> OUT2["outbound channel adapter"]
    OUT2 --> Q3[(invalid-order.q)]
```

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)
* Spring Integration 7.2 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-integration
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── IntegrationConfig.java
    │   │   ├── Sender.java
    │   │   └── SpringJmsApplication.java
    │   └── resources
    │       └── application.yml
    └── test
        └── java/com/codenotfound/jms
            └── SpringJmsApplicationTest.java
```

## Maven Setup

Besides `spring-boot-starter-activemq`, the project uses two dependencies, both with a version managed by Spring Boot:

* `spring-boot-starter-integration` brings the core of Spring Integration. Spring Boot also enables it, so you don't need `@EnableIntegration`.
* `spring-integration-jms` has the JMS adapters and gateways, and the `Jms` factory class of the Java DSL.

The [ActiveMQ tutorial](../spring-jms-activemq-hello-world/README.md#maven-setup) explains the other dependencies and the `quiet-tests` profile.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>

  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.1</version>
    <relativePath /> <!-- lookup parent from repository -->
  </parent>

  <groupId>com.codenotfound</groupId>
  <artifactId>spring-jms-integration</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-integration</name>
  <description>Spring JMS Integration Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-integration</url>

  <properties>
    <java.version>25</java.version>
  </properties>

  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-activemq</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-integration</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.integration</groupId>
      <artifactId>spring-integration-jms</artifactId>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-activemq-test</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.apache.activemq</groupId>
      <artifactId>activemq-broker</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
    </plugins>
  </build>

  <profiles>
    <profile>
      <!-- hides JVM warnings in the test output that are not caused by our code: the Mockito agent
        being loaded dynamically and the class data sharing warning it causes -->
      <id>quiet-tests</id>
      <activation>
        <jdk>[24,)</jdk>
      </activation>
      <properties>
        <argLine>-Xshare:off -XX:+EnableDynamicAgentLoading</argLine>
      </properties>
    </profile>
  </profiles>

</project>
```

The `application.yml` only sets the broker URL and the log levels:

```yaml
spring:
  activemq:
    broker-url: tcp://localhost:61616

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

## Define the Integration Flow

The `IntegrationConfig` class defines the flow as an [`IntegrationFlow`](https://docs.spring.io/spring-integration/reference/dsl.html) bean. You read it from top to bottom, like the diagram:

```java
package com.codenotfound.jms;

import jakarta.jms.ConnectionFactory;
import org.springframework.boot.jms.ConnectionFactoryUnwrapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.handler.LoggingHandler;
import org.springframework.integration.jms.dsl.Jms;
import org.springframework.jms.core.JmsTemplate;

@Configuration
public class IntegrationConfig {

  public static final String ORDER_QUEUE = "order.q";
  public static final String SHIPPING_QUEUE = "shipping.q";
  public static final String INVALID_ORDER_QUEUE = "invalid-order.q";

  private static final String LOG_CATEGORY = "com.codenotfound.jms.OrderFlow";

  @Bean
  IntegrationFlow orderFlow(ConnectionFactory connectionFactory, JmsTemplate jmsTemplate) {
    return IntegrationFlow
        // receive the orders from the order queue
        .from(Jms.messageDrivenChannelAdapter(
            ConnectionFactoryUnwrapper.unwrapCaching(connectionFactory)).destination(ORDER_QUEUE))
        .log(LoggingHandler.Level.INFO, LOG_CATEGORY, message -> "received " + message.getPayload())
        // let only valid orders pass, send the others to the invalid order queue
        .filter(String.class, order -> order.startsWith("order-"),
            filter -> filter.discardFlow(invalid -> invalid
                .log(LoggingHandler.Level.WARN, LOG_CATEGORY,
                    message -> "discarded " + message.getPayload())
                .handle(Jms.outboundAdapter(jmsTemplate).destination(INVALID_ORDER_QUEUE))))
        // turn the order into a shipment
        .transform(String.class, order -> "shipment for " + order)
        .log(LoggingHandler.Level.INFO, LOG_CATEGORY, message -> "sending " + message.getPayload())
        // send the shipment to the shipping queue
        .handle(Jms.outboundAdapter(jmsTemplate).destination(SHIPPING_QUEUE))
        .get();
  }
}
```

* `Jms.messageDrivenChannelAdapter()` is the inbound adapter. It starts a listener container on `order.q`, just like a `@JmsListener`, and turns every JMS message into a Spring Integration message. It gets the `ConnectionFactory` without the caching wrapper of Spring Boot, because a listener container [does its own caching](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/listener/DefaultMessageListenerContainer.html). The [Spring JMS Listener Example](../spring-jms-listener/README.md) explains `ConnectionFactoryUnwrapper`.
* `log()` writes the message to the log, with the category `com.codenotfound.jms.OrderFlow`. The function decides what to log: here only the payload.
* `filter()` passes the orders that start with `order-`. By default a filter silently drops the other messages; the `discardFlow` sends them to a small flow of their own instead, which logs a warning and sends them to `invalid-order.q`.
* `transform()` turns the order into a shipment: a new message with the result as payload.
* `Jms.outboundAdapter()` is the outbound adapter. It sends the message to `shipping.q` with the `JmsTemplate` of Spring Boot, so the `spring.jms.template.*` properties apply to it.

You don't define channels between the steps: the DSL connects them with a `DirectChannel`, which calls the next endpoint on the same thread. The whole flow runs on the thread of the listener container, as you'll see in the log output.

> [!NOTE]
> The old version of this tutorial wired the same kind of flow by hand, with a `JmsMessageDrivenEndpoint`, a `ChannelPublishingJmsMessageListener`, channel beans and `@ServiceActivator` annotations. The Java DSL creates all of these for you.

## Send the Orders

The `Sender` puts the orders on `order.q` with the `JmsTemplate`. It doesn't know about Spring Integration: for the sender, the flow is just another consumer of the queue.

```java
package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsTemplate jmsTemplate;

  public Sender(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  public void send(String order) {
    LOGGER.info("sending order='{}'", order);
    jmsTemplate.convertAndSend(IntegrationConfig.ORDER_QUEUE, order);
  }
}
```

## Testing the Integration Flow

The `SpringJmsApplicationTest` sends a valid and an invalid order, and receives the result from the queue where it should end up. The test sets a receive timeout on the `JmsTemplate`, so a missing message fails the test instead of blocking it.

```java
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
```

Run the tests from the project root folder (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

```text
[INFO] Running com.codenotfound.jms.SpringJmsApplicationTest

  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.2.1)

2026-12-15T17:46:30.341+01:00  INFO 40208 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 1.263 seconds (process running for 2.062)
2026-12-15T17:46:30.754+01:00  INFO 40208 --- [           main] com.codenotfound.jms.Sender              : sending order='no order'
2026-12-15T17:46:30.774+01:00  INFO 40208 --- [erContainer#0-1] com.codenotfound.jms.OrderFlow           : received no order
2026-12-15T17:46:30.776+01:00  WARN 40208 --- [erContainer#0-1] com.codenotfound.jms.OrderFlow           : discarded no order
2026-12-15T17:46:30.831+01:00  INFO 40208 --- [           main] com.codenotfound.jms.Sender              : sending order='order-001'
2026-12-15T17:46:30.833+01:00  INFO 40208 --- [erContainer#0-1] com.codenotfound.jms.OrderFlow           : received order-001
2026-12-15T17:46:30.835+01:00  INFO 40208 --- [erContainer#0-1] com.codenotfound.jms.OrderFlow           : sending shipment for order-001
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.080 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

The log lines of the flow show each step, all on the thread of the listener container. The invalid order gets the warning of the discard flow.

In this tutorial you learned what channel adapters are, and how to write a flow with the Java DSL of Spring Integration that receives from a queue, filters and transforms the messages, and sends them to another queue.

Next, send a request and wait for the reply with the [Spring JMS Integration Gateway Example](../spring-jms-integration-gateway/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
