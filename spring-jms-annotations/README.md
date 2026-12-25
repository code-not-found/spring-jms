# Spring JMS Annotations Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-annotations/)._

This guide walks you through what a [`@JmsListener`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/annotation/JmsListener.html) method of [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html) can do besides receiving a `String`: get the headers and properties of a message, reply with its return value, consume with several threads, and be stopped and started while the application runs.

## What You Will Build

You will build an application with three listeners:

* an **order** listener that reads headers and properties of the message, and replies with a status, either to a status queue or to the queue that the sender asked for,
* a **status** listener that receives the replies as a Spring `Message`, with all their headers,
* an **audit** listener that you stop and start in code.

An automated test checks each of them against an embedded ActiveMQ broker.

## What You Need

* About 12 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker.

This tutorial builds on the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md), the [Spring JMS JmsTemplate Example](../spring-jms-jmstemplate/README.md) (for the `JmsClient` we send with) and the [Spring JMS Listener Example](../spring-jms-listener/README.md) (for the listener containers).

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## What Can a @JmsListener Method Do?

With Spring Boot, `@JmsListener` works out of the box: Spring Boot enables the annotation support (you don't need `@EnableJms`) and creates the container factory that the listeners use. The annotation has a handful of attributes:

| Attribute | What it does |
| --- | --- |
| `destination` | The queue (or topic) to listen to. Property placeholders like `${...}` work. |
| `id` | The name of the listener container. Use it to find the container in the `JmsListenerEndpointRegistry`. |
| `containerFactory` | The bean name of the container factory, when it isn't the default `jmsListenerContainerFactory`. |
| `concurrency` | The number of consumers, for example `"1-5"`. Overrides the concurrency of the factory. |
| `selector` | A message selector, see the [Spring JMS Message Selector Example](../spring-jms-message-selector/README.md). |
| `subscription` | The name of a durable or shared subscription on a topic. |

The method itself is just as flexible. Its parameters can be the payload, single headers, all headers, the Spring `Message`, the raw JMS `Message` or the JMS `Session`, in any order. And what it returns can be sent as a reply. This tutorial shows the most useful ones; the [Spring reference documentation](https://docs.spring.io/spring-framework/reference/integration/jms/annotated.html#jms-annotated-method-signature) lists them all.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-annotations
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── AuditListener.java
    │   │   ├── OrderListener.java
    │   │   ├── Sender.java
    │   │   ├── SpringJmsApplication.java
    │   │   └── StatusListener.java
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
  <artifactId>spring-jms-annotations</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-annotations</name>
  <description>Spring JMS Annotations Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-annotations</url>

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

The `application.yml` sets a receive timeout on the `JmsTemplate`, which the `JmsClient` uses too. We need it for `sendAndReceive()`: without a timeout, it would wait forever for a reply that doesn't come.

```yaml
spring:
  activemq:
    broker-url: tcp://localhost:61616
  jms:
    template:
      # how long sendAndReceive() waits for the reply
      receive-timeout: 5s

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

## Send Messages with Headers and Properties

The `Sender` uses the `JmsClient` that Spring Boot creates. `sendOrder()` passes a map of headers along with the order:

* `JmsHeaders.CORRELATION_ID` becomes the `JMSCorrelationID` header of the JMS message. We use the order number as correlation ID.
* `priority` is not a JMS header, so Spring sets it as a JMS *property* of the message: a custom key-value pair that travels with the message, and that a message selector can filter on.

`sendOrderAndReceiveStatus()` sends an order and waits for the reply, and `sendAuditEvent()` sends a plain event to the audit queue.

```java
package com.codenotfound.jms;

import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsClient;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsClient jmsClient;

  public Sender(JmsClient jmsClient) {
    this.jmsClient = jmsClient;
  }

  public void sendOrder(String order, String priority) {
    LOGGER.info("sending order='{}' with priority='{}'", order, priority);
    jmsClient.destination(OrderListener.ORDER_QUEUE)
        .send(order, Map.of(JmsHeaders.CORRELATION_ID, order, "priority", priority));
  }

  public Optional<String> sendOrderAndReceiveStatus(String order) {
    LOGGER.info("sending order='{}' and waiting for the status", order);
    return jmsClient.destination(OrderListener.ORDER_QUEUE).sendAndReceive(order, String.class);
  }

  public void sendAuditEvent(String event) {
    LOGGER.info("sending audit event='{}'", event);
    jmsClient.destination(AuditListener.AUDIT_QUEUE).send(event);
  }
}
```

## Read Headers and Properties

The `OrderListener` receives the orders. Its method parameters are annotated, so Spring knows what to pass:

* `@Payload` is the body of the message, converted to the parameter type: a `String` for our `TextMessage`. A parameter without annotation is also the payload, so `@Payload` is optional; it makes the method easier to read when it has several parameters.
* `@Header(JmsHeaders.MESSAGE_ID)` is the `JMSMessageID` that the broker gave the message. The [`JmsHeaders`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/support/JmsHeaders.html) constants name all the JMS headers.
* `@Header(name = "priority", defaultValue = "normal")` is our JMS property. When a message doesn't have it, Spring passes the default value. Without a `defaultValue`, a missing header is an error, unless you set `required = false`.

```java
package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Component;

@Component
public class OrderListener {

  public static final String ORDER_QUEUE = "order.q";
  public static final String STATUS_QUEUE = "status.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderListener.class);

  @JmsListener(id = "order", destination = ORDER_QUEUE, concurrency = "1-5")
  @SendTo(STATUS_QUEUE)
  public String receiveOrder(@Payload String order,
      @Header(JmsHeaders.MESSAGE_ID) String messageId,
      @Header(name = "priority", defaultValue = "normal") String priority) {
    LOGGER.info("received order='{}' with messageId='{}' and priority='{}'", order, messageId,
        priority);
    return "Accepted";
  }
}
```

The `concurrency = "1-5"` attribute gives this listener its own number of consumers: the container starts one, and adds up to five when orders arrive faster than one consumer can process them. The `id` names the container; it also shows up in the name of the listener threads (`order-1`).

## Reply with the Return Value

The method returns `"Accepted"`. When a `@JmsListener` method returns a value, Spring converts it to a message and sends it as a **reply**. Where to?

1. To the `JMSReplyTo` destination of the incoming message, when the sender set one.
2. Otherwise to the destination of the [`@SendTo`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/messaging/handler/annotation/SendTo.html) annotation: here `status.q`.

Spring also links the reply to the request: it [sets the `JMSCorrelationID` of the reply](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/listener/adapter/AbstractAdaptableMessageListener.html#postProcessResponse(jakarta.jms.Message,jakarta.jms.Message)) to the correlation ID of the request, or to its message ID when the request has no correlation ID.

```mermaid
flowchart TD
    A["sendOrder()"] -- "order, no JMSReplyTo" --> O[(order.q)]
    B["sendOrderAndReceiveStatus()"] -- "order, JMSReplyTo = temporary queue" --> O
    O --> L["OrderListener<br/>returns 'Accepted'"]
    L -- "no JMSReplyTo: @SendTo" --> S[(status.q)]
    S --> SL[StatusListener]
    L -- "JMSReplyTo set" --> T[(temporary queue)]
    T --> B
```

The `StatusListener` receives the replies of `status.q`. Its parameter is a Spring [`Message<String>`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/messaging/Message.html): the payload together with all the headers and properties of the JMS message. The listener keeps the messages in a `BlockingQueue`, so the test can check them.

```java
package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@Component
public class StatusListener {

  private static final Logger LOGGER = LoggerFactory.getLogger(StatusListener.class);

  private final BlockingQueue<Message<String>> statuses = new LinkedBlockingQueue<>();

  public BlockingQueue<Message<String>> getStatuses() {
    return statuses;
  }

  @JmsListener(destination = OrderListener.STATUS_QUEUE)
  public void receiveStatus(Message<String> status) {
    LOGGER.info("received status='{}' with correlationId='{}'", status.getPayload(),
        status.getHeaders().get(JmsHeaders.CORRELATION_ID));
    statuses.add(status);
  }
}
```

`sendOrderAndReceiveStatus()` in the `Sender` uses the other route. `sendAndReceive()` creates a temporary queue, sets it as the `JMSReplyTo` of the order, and waits on that queue for the reply. The `OrderListener` doesn't change at all: because the order has a `JMSReplyTo`, the status goes to the temporary queue instead of `status.q`.

> [!TIP]
> To choose the reply destination at runtime, return a [`JmsResponse`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/listener/adapter/JmsResponse.html), for example `JmsResponse.forQueue("Accepted", "status.q")`. A method that returns `void` (or `null`) sends no reply.

## Stop and Start a Listener

Every listener container is a bean in the [`JmsListenerEndpointRegistry`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/config/JmsListenerEndpointRegistry.html). With the `id` of the `@JmsListener`, you get its container from the registry, and you can stop and start it while the application runs. For example to pause processing while a system that the listener calls is down.

The `AuditListener` does that for its own container:

```java
package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.listener.MessageListenerContainer;
import org.springframework.stereotype.Component;

@Component
public class AuditListener {

  public static final String AUDIT_QUEUE = "audit.q";

  private static final String LISTENER_ID = "audit";

  private static final Logger LOGGER = LoggerFactory.getLogger(AuditListener.class);

  private final BlockingQueue<String> events = new LinkedBlockingQueue<>();

  private final JmsListenerEndpointRegistry registry;

  public AuditListener(JmsListenerEndpointRegistry registry) {
    this.registry = registry;
  }

  public BlockingQueue<String> getEvents() {
    return events;
  }

  // the id names the listener container, so we can find it in the registry
  @JmsListener(id = LISTENER_ID, destination = AUDIT_QUEUE)
  public void receiveEvent(String event) {
    LOGGER.info("received audit event='{}'", event);
    events.add(event);
  }

  public void start() {
    LOGGER.info("starting the audit listener");
    container().start();
  }

  public void stop() {
    LOGGER.info("stopping the audit listener");
    container().stop();
  }

  public boolean isRunning() {
    return container().isRunning();
  }

  private MessageListenerContainer container() {
    return registry.getListenerContainer(LISTENER_ID);
  }
}
```

When the container is stopped, the messages stay on the queue, and the listener receives them as soon as the container is started again. The container keeps its consumer while it is stopped, so the broker may already push a message to the application. ActiveMQ then logs a one-time warning ("Received a message on a connection which is not yet started"), keeps the message, and delivers it to the listener after the start. You'll see that warning in the test output below.

> [!NOTE]
> To not start a listener with the application at all, use a container factory with `setAutoStartup(false)`, and start the container when you need it. With the `spring.jms.listener.auto-startup` property you can do that for all listeners of the default factory.

## Testing the Listeners

The `SpringJmsApplicationTest` checks each feature:

* `testReplyIsSentToSendToQueue()` sends an order with priority `high`, and checks that the status listener receives `Accepted`, with the order number as correlation ID.
* `testReplyIsSentToReplyToQueue()` sends an order with `sendAndReceive()`, receives `Accepted`, and checks that nothing arrived on `status.q`.
* `testConcurrency()` checks the number of consumers of the order listener's container.
* `testStopAndStartListener()` stops the audit listener, sends an event, checks that it isn't received within 2 seconds, starts the listener again, and then receives the event.

```java
package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.listener.DefaultMessageListenerContainer;
import org.springframework.jms.support.JmsHeaders;
import org.springframework.messaging.Message;

// vm:// starts an embedded broker inside the test JVM, so no broker needs to be running
@SpringBootTest(properties = "spring.activemq.broker-url=vm://localhost?broker.persistent=false")
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private StatusListener statusListener;

  @Autowired
  private AuditListener auditListener;

  @Autowired
  private JmsListenerEndpointRegistry registry;

  @Test
  void testReplyIsSentToSendToQueue() throws Exception {
    sender.sendOrder("order-001", "high");

    Message<String> status = statusListener.getStatuses().poll(10, TimeUnit.SECONDS);
    assertThat(status).isNotNull();
    assertThat(status.getPayload()).isEqualTo("Accepted");
    assertThat(status.getHeaders()).containsEntry(JmsHeaders.CORRELATION_ID, "order-001");
  }

  @Test
  void testReplyIsSentToReplyToQueue() throws Exception {
    assertThat(sender.sendOrderAndReceiveStatus("order-002")).contains("Accepted");

    // the reply went to the JMSReplyTo queue instead of the @SendTo queue
    assertThat(statusListener.getStatuses().poll(1, TimeUnit.SECONDS)).isNull();
  }

  @Test
  void testConcurrency() {
    assertThat(registry.getListenerContainer("order"))
        .isInstanceOfSatisfying(DefaultMessageListenerContainer.class, container -> {
          assertThat(container.getConcurrentConsumers()).isEqualTo(1);
          assertThat(container.getMaxConcurrentConsumers()).isEqualTo(5);
        });
  }

  @Test
  void testStopAndStartListener() throws Exception {
    auditListener.stop();
    assertThat(auditListener.isRunning()).isFalse();

    sender.sendAuditEvent("order-003 shipped");
    // the event waits on the queue while the listener is stopped
    assertThat(auditListener.getEvents().poll(2, TimeUnit.SECONDS)).isNull();

    auditListener.start();
    assertThat(auditListener.isRunning()).isTrue();
    assertThat(auditListener.getEvents().poll(10, TimeUnit.SECONDS))
        .isEqualTo("order-003 shipped");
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

2026-12-15T17:17:11.647+01:00  INFO 38344 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 1.081 seconds (process running for 2.13)
2026-12-15T17:17:12.152+01:00  INFO 38344 --- [           main] com.codenotfound.jms.Sender              : sending order='order-001' with priority='high'
2026-12-15T17:17:12.184+01:00  INFO 38344 --- [        order-1] com.codenotfound.jms.OrderListener       : received order='order-001' with messageId='ID:my-computer-52241-1797351431482-4:4:1:1:1' and priority='high'
2026-12-15T17:17:12.188+01:00  INFO 38344 --- [ntContainer#0-1] com.codenotfound.jms.StatusListener      : received status='Accepted' with correlationId='order-001'
2026-12-15T17:17:12.233+01:00  INFO 38344 --- [           main] com.codenotfound.jms.AuditListener       : stopping the audit listener
2026-12-15T17:17:12.234+01:00  INFO 38344 --- [           main] com.codenotfound.jms.Sender              : sending audit event='order-003 shipped'
2026-12-15T17:17:12.243+01:00  WARN 38344 --- [//localhost#0-1] o.a.activemq.ActiveMQSessionExecutor     : Received a message on a connection which is not yet started. Have you forgotten to call Connection.start()? ...
2026-12-15T17:17:14.238+01:00  INFO 38344 --- [           main] com.codenotfound.jms.AuditListener       : starting the audit listener
2026-12-15T17:17:14.241+01:00  INFO 38344 --- [        audit-1] com.codenotfound.jms.AuditListener       : received audit event='order-003 shipped'
2026-12-15T17:17:14.251+01:00  INFO 38344 --- [           main] com.codenotfound.jms.Sender              : sending order='order-002' and waiting for the status
2026-12-15T17:17:14.257+01:00  INFO 38344 --- [        order-1] com.codenotfound.jms.OrderListener       : received order='order-002' with messageId='ID:my-computer-52241-1797351431482-4:4:1:1:2' and priority='normal'
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.115 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

The order with priority `high` shows the property, the order from `sendAndReceive()` falls back to the default `normal`. Note that there's no `StatusListener` line for `order-002`: that status went to the temporary queue. The long ActiveMQ warning is cut short here.

In this tutorial you learned how to read headers and properties in a `@JmsListener` method, how to reply with the return value to a `@SendTo` destination or to the `JMSReplyTo` of the request, how to set the concurrency of a single listener, and how to stop and start a listener.

Next, send and receive Java objects as JSON in the [Spring JMS Message Converter Example](../spring-jms-message-converter/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
