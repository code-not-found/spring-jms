# Spring JMS JmsTemplate Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-jmstemplate/)._

This guide walks you through the process of sending and synchronously receiving messages with the [`JmsTemplate`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/core/JmsTemplate.html) of [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html), and with the `JmsClient` that Spring Framework 7 added next to it. You will use them for a request and reply over two queues, matched with a correlation ID.

## What You Will Build

You will build an application that sends an **order** to an `order.q` queue. A listener processes the order and sends back a **status** to a `status.q` queue. The sender then waits for the status of *its* order, picking it out of the status queue with a message selector on the correlation ID. You will build the sender twice: with the `JmsTemplate` and with the `JmsClient`. An automated test checks both, against an embedded ActiveMQ broker.

## What You Need

* About 11 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker.

This tutorial builds on the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md). Start there if you are new to Spring JMS.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## What is the Spring JmsTemplate?

The `JmsTemplate` is the central class of Spring JMS for sending messages, and for receiving them synchronously: you ask for a message and wait for it, instead of having a listener called when one arrives. It takes care of the JMS boilerplate: it gets a connection and a session from the connection factory, creates the producer or consumer, converts your object to a JMS message (or back), and releases the resources again, also when something goes wrong.

Spring Framework 7 added the [`JmsClient`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/core/JmsClient.html): the same operations with a fluent API, in the style of the `RestClient` and `JdbcClient`. Its receive methods return an `Optional`, and it works with Spring's `Message` abstraction and headers. Spring Boot creates both, and the `JmsClient` it creates delegates to the `JmsTemplate`, so they share the same settings.

The flow we build looks like this:

```mermaid
flowchart TD
    S[Sender] -- "1. order, JMSCorrelationID = id" --> O[(order.q)]
    O --> R[Receiver]
    R -- "2. status 'Accepted', JMSCorrelationID = id" --> T[(status.q)]
    T -- "3. receive with selector JMSCorrelationID = 'id'" --> S
```

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-jmstemplate
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── ClientSender.java
    │   │   ├── Receiver.java
    │   │   ├── Sender.java
    │   │   └── SpringJmsApplication.java
    │   └── resources
    │       └── application.yml
    └── test
        └── java/com/codenotfound/jms
            └── SpringJmsApplicationTest.java
```

## Maven Setup

The project uses `spring-boot-starter-activemq` for Spring JMS and the ActiveMQ client, and the ActiveMQ broker (`activemq-broker`) in the `test` scope for the embedded broker of the test. The [ActiveMQ tutorial](../spring-jms-activemq-hello-world/README.md#maven-setup) explains these dependencies and the `quiet-tests` profile.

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
  <artifactId>spring-jms-jmstemplate</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-jmstemplate</name>
  <description>Spring JMS JmsTemplate Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-jmstemplate</url>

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

## Configuring the JmsTemplate

The `JmsTemplate` was originally designed to be used inside a Jakarta EE application server, which pools the JMS connections and sessions. Without such a server, opening a new connection and session for every message would be slow. Spring Boot solves that for us: it wraps the connection factory of the broker in a [`CachingConnectionFactory`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/connection/CachingConnectionFactory.html) before it gives it to the `JmsTemplate`. That factory keeps one connection open and caches sessions and message producers. By default it caches one session; set `spring.jms.cache.session-cache-size` when many threads send at the same time.

The other defaults of the template are fine for most applications: sessions are not transacted and acknowledge automatically, destination names are resolved to queues, and a `SimpleMessageConverter` converts a `String` to a `TextMessage` (and a `Map` to a `MapMessage`, a `byte[]` to a `BytesMessage` and a `Serializable` to an `ObjectMessage`).

We change two settings with the `spring.jms.template.*` properties in the `application.yml`:

```yaml
spring:
  activemq:
    broker-url: tcp://localhost:61616
  jms:
    template:
      # where convertAndSend() sends to when we don't name a destination
      default-destination: order.q
      # how long a receive waits for a message before it gives up
      receive-timeout: 5s

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

* `default-destination` is the destination of the send and receive methods that don't take one. Our `Sender` uses it to send the orders, and the `Receiver` listens to the same queue through a property placeholder.
* `receive-timeout` is how long a receive call waits for a message. Without it, the template uses a timeout of 0, which means **wait forever**: a receive for a status that never comes would block the calling thread for good. With `5s`, the receive returns `null` (or an empty `Optional` with the `JmsClient`) after 5 seconds.

Other `spring.jms.template.*` properties set the delivery mode, priority, time-to-live and delivery delay of the messages you send. See the [Spring Boot application properties](https://docs.spring.io/spring-boot/appendix/application-properties/index.html#appendix.application-properties.integration) for the complete list.

## Send a Message with the JmsTemplate

The `JmsTemplate` has two ways to send a message:

1. `send(destination, messageCreator)`: you create the JMS message yourself, with the JMS `Session` that the `MessageCreator` callback gets.
2. `convertAndSend(destination, object, messagePostProcessor)`: the message converter of the template creates the message from your object, and the optional `MessagePostProcessor` can change the message before it is sent, for example to set headers or properties.

The `Sender` uses the second approach. It generates a random correlation ID and sets it as the `JMSCorrelationID` header of the order message in the `MessagePostProcessor`. Because we don't name a destination, the order goes to `order.q`, the default destination.

```java
package com.codenotfound.jms;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  public static final String STATUS_QUEUE = "status.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsTemplate jmsTemplate;

  public Sender(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  public String sendOrder(String orderNumber) {
    String correlationId = UUID.randomUUID().toString();
    LOGGER.info("sending order='{}' with correlationId='{}'", orderNumber, correlationId);

    // no destination: the message goes to the default destination of the template
    jmsTemplate.convertAndSend(orderNumber, message -> {
      message.setJMSCorrelationID(correlationId);
      return message;
    });

    return correlationId;
  }

  public String receiveOrderStatus(String correlationId) {
    // waits for the status with our correlation ID, at most the receive timeout
    String status = (String) jmsTemplate.receiveSelectedAndConvert(STATUS_QUEUE,
        "JMSCorrelationID = '" + correlationId + "'");
    LOGGER.info("received status='{}' for correlationId='{}'", status, correlationId);

    return status;
  }
}
```

The `receiveOrderStatus()` method receives the status synchronously, with `receiveSelectedAndConvert()`. The second argument is a [message selector](https://jakarta.ee/specifications/messaging/3.1/jakarta-messaging-spec-3.1#message-selection): an SQL-like condition on the headers and properties of a message. The broker only hands over a message from `status.q` that matches it, so the sender only gets the status of its own order, even when the statuses of other orders are waiting on the same queue. The [Spring JMS Message Selector Example](../spring-jms-message-selector/README.md) covers selectors in more detail.

## Reply from a Listener

The `Receiver` listens to the order queue. The `destination` of the `@JmsListener` is the property placeholder `${spring.jms.template.default-destination}`, so the queue name is only defined in the `application.yml`.

The `@Header` annotation gives us the `JMSCorrelationID` of the order (`JmsHeaders.CORRELATION_ID` is the name of the header in Spring's message abstraction). The receiver then sends the status with the first approach, `send()` with a `MessageCreator`: it creates a `TextMessage` with the `Session` it gets, and copies the correlation ID of the order to it.

```java
package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import jakarta.jms.TextMessage;

@Component
public class Receiver {

  private static final Logger LOGGER = LoggerFactory.getLogger(Receiver.class);

  private final JmsTemplate jmsTemplate;

  public Receiver(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  @JmsListener(destination = "${spring.jms.template.default-destination}")
  public void receiveOrder(String orderNumber,
      @Header(JmsHeaders.CORRELATION_ID) String correlationId) {
    LOGGER.info("received order='{}' with correlationId='{}'", orderNumber, correlationId);

    jmsTemplate.send(Sender.STATUS_QUEUE, session -> {
      TextMessage status = session.createTextMessage("Accepted");
      status.setJMSCorrelationID(correlationId);
      return status;
    });
    LOGGER.info("sent status='Accepted' for correlationId='{}'", correlationId);
  }
}
```

> [!NOTE]
> JMS also has a header for this: the sender can set `JMSReplyTo` to the destination it expects the reply on, and a `@JmsListener` method that returns a value sends it there. The [Spring JMS Annotations Example](../spring-jms-annotations/README.md) shows how.

## Do the Same with the JmsClient

The `ClientSender` does the same as the `Sender`, with the `JmsClient` that Spring Boot creates:

* `destination(...)` returns an `OperationSpec` for a queue, on which you call the operation. The `JmsClient` has no default destination, so we name the order queue.
* `send(payload, headers)` converts the payload to a message and sets the headers. Spring maps the `JmsHeaders.CORRELATION_ID` header to the `JMSCorrelationID` of the JMS message.
* `receive(selector, String.class)` receives a message that matches the selector, converts it to a `String`, and returns an `Optional` that is empty when no message arrived within the receive timeout. As the `JmsClient` delegates to the `JmsTemplate`, that is the 5 seconds of the `application.yml`. `withReceiveTimeout(...)` on the `OperationSpec` sets a different timeout for one call.

```java
package com.codenotfound.jms;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsClient;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.stereotype.Component;

@Component
public class ClientSender {

  public static final String ORDER_QUEUE = "order.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(ClientSender.class);

  private final JmsClient jmsClient;

  public ClientSender(JmsClient jmsClient) {
    this.jmsClient = jmsClient;
  }

  public String sendOrder(String orderNumber) {
    String correlationId = UUID.randomUUID().toString();
    LOGGER.info("sending order='{}' with correlationId='{}'", orderNumber, correlationId);

    jmsClient.destination(ORDER_QUEUE)
        .send(orderNumber, Map.of(JmsHeaders.CORRELATION_ID, correlationId));

    return correlationId;
  }

  public Optional<String> receiveOrderStatus(String correlationId) {
    Optional<String> status = jmsClient.destination(Sender.STATUS_QUEUE)
        .receive("JMSCorrelationID = '" + correlationId + "'", String.class);
    LOGGER.info("received status='{}' for correlationId='{}'", status.orElse(null),
        correlationId);

    return status;
  }
}
```

The `JmsClient` can also do a complete request and reply in one call: `sendAndReceive()` sends a message with a temporary reply queue in its `JMSReplyTo` header, and waits for the reply on that queue.

## Testing the JmsTemplate and the JmsClient

The `SpringJmsApplicationTest` sends an order with each sender and checks that the status `Accepted` comes back. The third test receives a status for a correlation ID that nobody uses, which shows that the receive gives up after the receive timeout. Like in the [ActiveMQ tutorial](../spring-jms-activemq-hello-world/README.md#testing-the-spring-jms-template--listener), the test uses an embedded broker, through a `vm://` broker URL.

```java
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

2026-12-15T17:09:52.655+01:00  INFO 49388 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 1.061 seconds (process running for 2.05)
2026-12-15T17:09:58.147+01:00  INFO 49388 --- [           main] com.codenotfound.jms.Sender              : received status='null' for correlationId='unknown'
2026-12-15T17:09:58.188+01:00  INFO 49388 --- [           main] com.codenotfound.jms.Sender              : sending order='order-001' with correlationId='5d9110d9-955d-4c4e-8c23-63c8c2d74f33'
2026-12-15T17:09:58.203+01:00  INFO 49388 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received order='order-001' with correlationId='5d9110d9-955d-4c4e-8c23-63c8c2d74f33'
2026-12-15T17:09:58.206+01:00  INFO 49388 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : sent status='Accepted' for correlationId='5d9110d9-955d-4c4e-8c23-63c8c2d74f33'
2026-12-15T17:09:58.206+01:00  INFO 49388 --- [           main] com.codenotfound.jms.Sender              : received status='Accepted' for correlationId='5d9110d9-955d-4c4e-8c23-63c8c2d74f33'
2026-12-15T17:09:58.211+01:00  INFO 49388 --- [           main] com.codenotfound.jms.ClientSender        : sending order='order-002' with correlationId='bd88909d-108d-4a93-95e3-bb8a13f28eff'
2026-12-15T17:09:58.217+01:00  INFO 49388 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received order='order-002' with correlationId='bd88909d-108d-4a93-95e3-bb8a13f28eff'
2026-12-15T17:09:58.218+01:00  INFO 49388 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : sent status='Accepted' for correlationId='bd88909d-108d-4a93-95e3-bb8a13f28eff'
2026-12-15T17:09:58.219+01:00  INFO 49388 --- [           main] com.codenotfound.jms.ClientSender        : received status='Accepted' for correlationId='bd88909d-108d-4a93-95e3-bb8a13f28eff'
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 7.002 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

The test with the unknown correlation ID ran first: it took about 5.5 seconds from the start of the application before the receive returned `null`. For the orders, the receiver and the senders log the same correlation ID, and the status comes back on the `main` thread that waited for it.

In this tutorial you learned how to configure the `JmsTemplate` with Spring Boot properties, how to send messages with a `MessageCreator` and with a `MessagePostProcessor`, how to receive a specific message synchronously with a selector and a timeout, and how to do the same with the new `JmsClient`.

Next, take a closer look at receiving messages in the [Spring JMS Listener Example](../spring-jms-listener/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
