# Spring JMS Integration Gateway Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-integration-gateway/)._

This guide walks you through request and reply over JMS with the gateways of [Spring Integration](https://docs.spring.io/spring-integration/reference/). Your code calls a plain Java interface and gets the reply as the return value, while Spring Integration sends the request to a queue, and the service on the other side answers it.

## What You Will Build

You will build an application with both sides of a request and reply: an `OrderGateway` interface that sends an order and returns its status, and an `OrderService` that processes the orders from the queue. Spring Integration connects them with a JMS outbound gateway and a JMS inbound gateway. An automated test places a valid and an invalid order, and checks the status that comes back.

## What You Need

* About 7 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker.

This tutorial builds on the [Spring JMS Integration Example](../spring-jms-integration/README.md), which explains Spring Integration flows and the Maven setup.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## Channel Adapters and Gateways

The [Spring JMS Integration Example](../spring-jms-integration/README.md) uses channel adapters: they send or receive, in one direction. A [gateway](https://www.enterpriseintegrationpatterns.com/patterns/messaging/MessagingGateway.html) does a request and waits for the reply. Spring Integration has three of them in this example:

* A **messaging gateway** turns a call of a Java interface into a message, and the reply message into the return value. The code that calls it doesn't see any messaging API.
* The **JMS outbound gateway** sends the message to a queue as a JMS message, and waits for the JMS reply.
* The **JMS inbound gateway** receives the JMS message from the queue, passes it to a flow, and sends the result of the flow back as the JMS reply.

```mermaid
flowchart TD
    C["caller: orderGateway.placeOrder()"] --> G[OrderGateway]
    G --> OG["JMS outbound gateway"]
    OG -- request --> Q[(order.q)]
    Q --> IG["JMS inbound gateway"]
    IG --> S["OrderService.process()"]
    S -- status --> IG
    IG -- reply --> T[(temporary queue)]
    T --> OG
    OG --> G
    G -- status --> C
```

In a real system, the two sides would be two applications. Here they are in one application, so the test can call one and check the other.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)
* Spring Integration 7.2 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-integration-gateway
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── IntegrationConfig.java
    │   │   ├── OrderGateway.java
    │   │   ├── OrderService.java
    │   │   └── SpringJmsApplication.java
    │   └── resources
    │       └── application.yml
    └── test
        └── java/com/codenotfound/jms
            └── SpringJmsApplicationTest.java
```

## Maven Setup

The project has the same dependencies as the [Spring JMS Integration Example](../spring-jms-integration/README.md#maven-setup): `spring-boot-starter-activemq`, `spring-boot-starter-integration` and `spring-integration-jms`.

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
  <artifactId>spring-jms-integration-gateway</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-integration-gateway</name>
  <description>Spring JMS Integration Gateway Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-integration-gateway</url>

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

## The Gateway Interface and the Service

The `OrderGateway` is a plain interface. You don't implement it: Spring Integration creates a bean that implements it, from the flow below.

```java
package com.codenotfound.jms;

// Spring Integration implements this interface: see IntegrationFlow.from(OrderGateway.class)
public interface OrderGateway {

  // sends the order and waits for the status
  String placeOrder(String order);
}
```

The `OrderService` is a plain Spring bean too. It accepts the orders that start with `order-`, and rejects the others:

```java
package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class OrderService {

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderService.class);

  public String process(String order) {
    String status = order.startsWith("order-") ? "Accepted" : "Rejected";
    LOGGER.info("processed order='{}' with status='{}'", order, status);
    return status;
  }
}
```

## Connect Them with JMS Gateways

The `IntegrationConfig` class has a flow for each side:

```java
package com.codenotfound.jms;

import jakarta.jms.ConnectionFactory;
import org.springframework.boot.jms.ConnectionFactoryUnwrapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.handler.LoggingHandler;
import org.springframework.integration.jms.dsl.Jms;

@Configuration
public class IntegrationConfig {

  public static final String ORDER_QUEUE = "order.q";

  private static final String LOG_CATEGORY = "com.codenotfound.jms.OrderFlow";

  // the client side: from the OrderGateway to the order queue, and the reply back
  @Bean
  IntegrationFlow orderClientFlow(ConnectionFactory connectionFactory) {
    return IntegrationFlow.from(OrderGateway.class)
        .log(LoggingHandler.Level.INFO, LOG_CATEGORY,
            message -> "sending request " + message.getPayload())
        .handle(Jms.outboundGateway(connectionFactory).requestDestination(ORDER_QUEUE))
        .log(LoggingHandler.Level.INFO, LOG_CATEGORY,
            message -> "received reply " + message.getPayload())
        .get();
  }

  // the service side: from the order queue to the OrderService, and its result back as reply
  @Bean
  IntegrationFlow orderServiceFlow(ConnectionFactory connectionFactory, OrderService orderService) {
    return IntegrationFlow
        .from(Jms.inboundGateway(ConnectionFactoryUnwrapper.unwrapCaching(connectionFactory))
            .requestDestination(ORDER_QUEUE))
        .handle(String.class, (order, headers) -> orderService.process(order))
        .get();
  }
}
```

The `orderClientFlow` is the client side:

* `IntegrationFlow.from(OrderGateway.class)` creates the messaging gateway: a bean that implements `OrderGateway`. A call of `placeOrder()` sends the order as a message into the flow, and waits for the reply.
* `Jms.outboundGateway()` sends the message to `order.q`, and waits for the reply. We don't set a reply destination, so it creates a temporary queue for the replies, and sets it as the `JMSReplyTo` of the request. It waits up to 5 seconds by default (`receiveTimeout()`); after that, `placeOrder()` throws a `MessageTimeoutException`.
* The flow ends after the outbound gateway, so the reply goes back to the caller of `placeOrder()`.

The `orderServiceFlow` is the service side:

* `Jms.inboundGateway()` starts a listener container on `order.q`. Like in the [integration tutorial](../spring-jms-integration/README.md), it gets the `ConnectionFactory` without the caching wrapper of Spring Boot.
* `handle()` passes the payload of each request to the `OrderService`. What `process()` returns becomes the reply, which the inbound gateway sends to the `JMSReplyTo` of the request.

> [!NOTE]
> Without `IntegrationFlow.from(OrderGateway.class)`, you would annotate the interface with `@MessagingGateway(defaultRequestChannel = "...")`, and start the flow from that channel. Don't do both: Spring Boot also creates a gateway for every `@MessagingGateway` interface it finds, and that second gateway has no request channel.

Compare this with the [Spring JMS JmsTemplate Example](../spring-jms-jmstemplate/README.md), which does a request and reply by hand: a correlation ID, a status queue and a selector. With the gateways, the request and reply is one method call.

## Testing the Gateways

The `SpringJmsApplicationTest` calls the `OrderGateway` like any other bean, and checks the status it returns:

```java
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

2026-12-15T17:51:38.773+01:00  INFO 47700 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 1.269 seconds (process running for 2.074)
2026-12-15T17:51:39.176+01:00  INFO 47700 --- [           main] com.codenotfound.jms.OrderFlow           : sending request order-001
2026-12-15T17:51:39.202+01:00  INFO 47700 --- [enerContainer-1] com.codenotfound.jms.OrderService        : processed order='order-001' with status='Accepted'
2026-12-15T17:51:39.209+01:00  INFO 47700 --- [           main] com.codenotfound.jms.OrderFlow           : received reply Accepted
2026-12-15T17:51:39.255+01:00  INFO 47700 --- [           main] com.codenotfound.jms.OrderFlow           : sending request no order
2026-12-15T17:51:39.258+01:00  INFO 47700 --- [enerContainer-1] com.codenotfound.jms.OrderService        : processed order='no order' with status='Rejected'
2026-12-15T17:51:39.261+01:00  INFO 47700 --- [           main] com.codenotfound.jms.OrderFlow           : received reply Rejected
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.081 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

The client side of the flow runs on the `main` thread of the test, which waits for the reply. The `OrderService` runs on the thread of the inbound gateway's listener container.

In this tutorial you learned how a messaging gateway hides the messaging behind a Java interface, and how the JMS outbound and inbound gateways of Spring Integration carry a request and its reply over a queue.

This is the last of the [Spring JMS tutorials](../README.md). If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
