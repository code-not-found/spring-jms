# Spring JMS Topic Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-topic/)._

This guide walks you through publish/subscribe messaging with [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html): you send a message to a topic, and every subscriber of the topic gets a copy. You will also see how a durable subscription keeps the messages for a subscriber that is away.

## What You Will Build

You will build an application that publishes orders to a topic, with three subscribers: invoicing, shipping and audit. Each of them receives every order. The audit subscriber has a durable subscription. An automated test checks that every subscriber receives the order, that a message nobody subscribed to is lost, and that only the durable subscriber receives the orders it missed while it was disconnected.

## What You Need

* About 10 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker.

This tutorial builds on the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md). If you haven't read it yet, start there: it explains the project setup and the embedded broker of the test.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## Queues and Topics

JMS has two kinds of destinations. The other tutorials use queues; this one uses a topic.

| | Queue | Topic |
| --- | --- | --- |
| Who receives a message? | One consumer, even when several listen to the queue | Every subscriber of the topic |
| What if nobody listens? | The message waits on the queue | The message is lost, unless a durable subscription keeps it |
| Typical use | Hand out work: each order is processed once | Spread news: every service that is interested hears about the order |

The names in these tutorials end in `.q` for a queue and `.t` for a topic, but that is only a convention: the broker doesn't look at the name.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-topic
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── AuditListener.java
    │   │   ├── InvoiceListener.java
    │   │   ├── JmsConfig.java
    │   │   ├── Sender.java
    │   │   ├── ShippingListener.java
    │   │   └── SpringJmsApplication.java
    │   └── resources
    │       └── application.yml
    └── test
        └── java/com/codenotfound/jms
            └── SpringJmsApplicationTest.java
```

## Maven Setup

The project has the same dependencies as the [ActiveMQ tutorial](../spring-jms-activemq-hello-world/README.md#maven-setup), which explains them and the `quiet-tests` profile.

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
  <artifactId>spring-jms-topic</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-topic</name>
  <description>Spring JMS Topic Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-topic</url>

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

## Switch Spring JMS to Topics

In your code, a destination is just a name, like `order.t`. Spring JMS has to decide whether that name is a queue or a topic, and by default it picks a queue. The `spring.jms.pub-sub-domain` property switches it to topics ("pub-sub" is short for publish/subscribe):

```yaml
spring:
  activemq:
    broker-url: tcp://localhost:61616
  jms:
    # send to and listen on topics instead of queues
    pub-sub-domain: true

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

Spring Boot applies the property to the auto-configured `JmsTemplate` (and the `JmsClient` built on it) and to the default `@JmsListener` container factory. So the `Sender` publishes to the topic with a plain `convertAndSend()`:

```java
package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  public static final String ORDER_TOPIC = "order.t";

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsTemplate jmsTemplate;

  public Sender(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  public void publish(String order) {
    LOGGER.info("publishing order='{}'", order);
    jmsTemplate.convertAndSend(ORDER_TOPIC, order);
  }
}
```

> [!NOTE]
> The property switches the whole application to topics. To use queues and topics in one application, keep one of them on the auto-configured beans, and create a second `JmsTemplate` and container factory with `setPubSubDomain()` for the other. The [Spring JMS Listener Example](../spring-jms-listener/README.md) shows how to create an extra container factory.

## Subscribe to the Topic

A subscriber is a `@JmsListener` on the topic. The `InvoiceListener` keeps the orders it receives in a `BlockingQueue`, so the test can check them:

```java
package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class InvoiceListener {

  private static final Logger LOGGER = LoggerFactory.getLogger(InvoiceListener.class);

  private final BlockingQueue<String> orders = new LinkedBlockingQueue<>();

  @JmsListener(id = "invoice", destination = Sender.ORDER_TOPIC)
  public void receiveOrder(String order) {
    LOGGER.info("received order='{}' for invoice", order);
    orders.add(order);
  }

  public BlockingQueue<String> getOrders() {
    return orders;
  }
}
```

The `ShippingListener` is the same, with `id = "shipping"`. Every `@JmsListener` gets its own listener container, and so its own subscription: both listeners receive every order. Two listeners on a queue would share the orders instead.

These subscriptions are not durable. A subscription exists as long as its consumer is connected, and the broker only delivers the messages that are published while it exists. When the application stops, the subscription is gone, and so are the orders published in the meantime.

## Keep Messages with a Durable Subscription

A durable subscription stays on the broker when the subscriber disconnects. The broker keeps the messages for it, and delivers them when the subscriber connects again. The broker recognizes the subscriber by two names: the client ID of its connection, and the name of the subscription.

The `AuditListener` must not miss an order, so it uses a durable subscription with the name `audit`. It uses its own container factory:

```java
package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class AuditListener {

  private static final Logger LOGGER = LoggerFactory.getLogger(AuditListener.class);

  private final BlockingQueue<String> orders = new LinkedBlockingQueue<>();

  @JmsListener(id = "audit", destination = Sender.ORDER_TOPIC,
      containerFactory = "durableJmsListenerContainerFactory", subscription = "audit")
  public void receiveOrder(String order) {
    LOGGER.info("received order='{}' for audit", order);
    orders.add(order);
  }

  public BlockingQueue<String> getOrders() {
    return orders;
  }
}
```

The `durableJmsListenerContainerFactory` is configured like the default factory, with the `DefaultJmsListenerContainerFactoryConfigurer` of Spring Boot. On top of that, it makes the subscriptions durable and sets the client ID `orders-audit`:

```java
package com.codenotfound.jms;

import jakarta.jms.ConnectionFactory;
import org.springframework.boot.jms.ConnectionFactoryUnwrapper;
import org.springframework.boot.jms.autoconfigure.DefaultJmsListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.config.DefaultJmsListenerContainerFactory;

@Configuration
public class JmsConfig {

  @Bean
  DefaultJmsListenerContainerFactory durableJmsListenerContainerFactory(
      DefaultJmsListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory) {
    DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
    configurer.configure(factory, ConnectionFactoryUnwrapper.unwrapCaching(connectionFactory));
    // the broker keeps the messages of a durable subscription while the subscriber is away
    factory.setSubscriptionDurable(true);
    // a durable subscription belongs to a client ID, which only one connection can use at a time
    factory.setClientId("orders-audit");
    return factory;
  }
}
```

Spring Boot also has the properties `spring.jms.subscription-durable` and `spring.jms.client-id`, but they apply to every listener of the default factory, and that doesn't work here. Each listener container opens its own connection, and ActiveMQ allows only one connection per client ID. With the properties set, the second container fails to connect, and keeps retrying:

```text
Could not refresh JMS Connection for destination 'order.t' - retrying using FixedBackOffExecution[interval=5000, currentAttempts=0, maxAttempts=unlimited]. Cause: Broker: localhost - Client: orders-app already connected from vm://localhost#0
```

> [!NOTE]
> JMS 2.0 added shared subscriptions, which several connections can use, without a client ID. ActiveMQ Classic 6.3 doesn't support them yet: `createSharedDurableConsumer(Topic, name) is not supported`. Apache Artemis does; there you call `setSubscriptionShared(true)` on the factory.

A durable subscription keeps collecting messages until someone removes it, also when the subscriber never comes back. When you retire a subscriber, delete its subscription, for example in the broker console.

## Testing the Topic

The `SpringJmsApplicationTest` has three tests:

* `testEverySubscriberReceivesTheOrder()` publishes an order, and all three listeners receive it.
* `testMessageWithoutSubscriberIsLost()` publishes to the topic `test.t`, which nobody subscribed to, and then receives from it with the `JmsTemplate`. `receive()` subscribes only then, too late for the message: after the receive timeout of 2 seconds it returns `null`.
* `testOnlyDurableSubscriberReceivesMissedOrder()` disconnects the shipping and audit listeners, publishes an order, and connects them again. The invoice listener was connected all the time and receives the order right away. After the reconnect, only the audit listener receives it: the broker kept it for its durable subscription.

To disconnect a listener, the test looks up its container by `id` in the `JmsListenerEndpointRegistry` and calls `shutdown()`. Unlike `stop()`, which only pauses the container, this closes its consumer and its connection, like an application that stops. `initialize()` and `start()` connect it again.

A listener container subscribes in the background after it starts, so a message published right away could still miss it. Before each test, and after a reconnect, the test waits until [`isRegisteredWithDestination()`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/listener/DefaultMessageListenerContainer.html#isRegisteredWithDestination()) of the containers returns `true`, with [Awaitility](https://www.awaitility.org/), which comes with `spring-boot-starter-test`.

```java
package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.listener.DefaultMessageListenerContainer;

@SpringBootTest(properties = {"spring.activemq.broker-url=vm://localhost?broker.persistent=false",
    "spring.jms.template.receive-timeout=2s"})
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private InvoiceListener invoiceListener;

  @Autowired
  private ShippingListener shippingListener;

  @Autowired
  private AuditListener auditListener;

  @Autowired
  private JmsTemplate jmsTemplate;

  @Autowired
  private JmsListenerEndpointRegistry registry;

  // a subscriber only receives what is published after it subscribed, and the listener
  // containers subscribe in the background: wait for them before publishing
  @BeforeEach
  void waitForSubscribers() {
    for (String listenerId : new String[] {"invoice", "shipping", "audit"}) {
      waitForSubscriber(listenerId);
    }
  }

  @Test
  void testEverySubscriberReceivesTheOrder() throws InterruptedException {
    sender.publish("order-001");

    assertThat(invoiceListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-001");
    assertThat(shippingListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-001");
    assertThat(auditListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-001");
  }

  @Test
  void testMessageWithoutSubscriberIsLost() {
    // nobody subscribed to this topic when the message is published
    jmsTemplate.convertAndSend("test.t", "order-002");

    // receive() subscribes now: too late for the message
    assertThat(jmsTemplate.receive("test.t")).isNull();
  }

  @Test
  void testOnlyDurableSubscriberReceivesMissedOrder() throws InterruptedException {
    disconnect("shipping");
    disconnect("audit");

    sender.publish("order-003");
    assertThat(invoiceListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-003");

    reconnect("shipping");
    reconnect("audit");

    // the broker kept the order for the durable subscription only
    assertThat(auditListener.getOrders().poll(10, TimeUnit.SECONDS)).isEqualTo("order-003");
    assertThat(shippingListener.getOrders().poll(2, TimeUnit.SECONDS)).isNull();
  }

  // closes the consumer and the connection of a listener, like an application that stops
  private void disconnect(String listenerId) {
    container(listenerId).shutdown();
  }

  private void reconnect(String listenerId) {
    DefaultMessageListenerContainer container = container(listenerId);
    container.initialize();
    container.start();
    waitForSubscriber(listenerId);
  }

  private void waitForSubscriber(String listenerId) {
    await().atMost(Duration.ofSeconds(10)).until(container(listenerId)::isRegisteredWithDestination);
  }

  private DefaultMessageListenerContainer container(String listenerId) {
    return (DefaultMessageListenerContainer) registry.getListenerContainer(listenerId);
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

2026-12-15T17:41:07.353+01:00  INFO 49352 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 0.923 seconds (process running for 1.729)
2026-12-15T17:41:11.368+01:00  INFO 49352 --- [           main] com.codenotfound.jms.Sender              : publishing order='order-003'
2026-12-15T17:41:11.375+01:00  INFO 49352 --- [      invoice-1] com.codenotfound.jms.InvoiceListener     : received order='order-003' for invoice
2026-12-15T17:41:11.483+01:00  INFO 49352 --- [        audit-2] com.codenotfound.jms.AuditListener       : received order='order-003' for audit
2026-12-15T17:41:13.891+01:00  INFO 49352 --- [           main] com.codenotfound.jms.Sender              : publishing order='order-001'
2026-12-15T17:41:13.893+01:00  INFO 49352 --- [      invoice-1] com.codenotfound.jms.InvoiceListener     : received order='order-001' for invoice
2026-12-15T17:41:13.893+01:00  INFO 49352 --- [        audit-2] com.codenotfound.jms.AuditListener       : received order='order-001' for audit
2026-12-15T17:41:13.893+01:00  INFO 49352 --- [     shipping-2] com.codenotfound.jms.ShippingListener    : received order='order-001' for shipping
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 7.783 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

The test methods run in an order that JUnit picks. The test of the lost message logs nothing. In the durable test, the invoice listener receives `order-003` right away, the audit listener after the reconnect (its thread is now `audit-2`, of the new consumer), and the shipping listener never.

In this tutorial you learned how to switch Spring JMS to topics, how every subscriber of a topic receives a copy of a message, and how a durable subscription keeps the messages for a subscriber that is away.

Next, connect JMS to the rest of your application with the [Spring JMS Integration Example](../spring-jms-integration/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
