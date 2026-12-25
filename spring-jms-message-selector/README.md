# Spring JMS Message Selector Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-message-selector/)._

This guide walks you through filtering the messages that a [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html) listener receives with a message selector: a condition on the headers and properties of a message, which the broker checks before it hands the message to the listener.

## What You Will Build

You will build an application that sends orders to a single queue, with the country and the amount of each order as JMS properties. Three `@JmsListener` methods each take their part of the orders: the large orders, the small orders from the Benelux, and the other small orders. An automated test checks that every order ends up at the right listener, and shows what happens to an order that matches none of the selectors.

## What You Need

* About 9 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker.

This tutorial builds on the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md) and the [Spring JMS Annotations Example](../spring-jms-annotations/README.md), which shows how to send JMS properties with the `JmsClient`.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## What Is a Message Selector?

A message selector lets a consumer say which messages it is interested in. It is a `String` with a condition, in a syntax based on the `WHERE` clause of SQL, for example `amount >= 1000 AND country = 'BE'`. The broker only delivers the messages for which the condition is true.

A selector can use the JMS properties of a message, and these headers: `JMSDeliveryMode`, `JMSPriority`, `JMSMessageID`, `JMSTimestamp`, `JMSCorrelationID` and `JMSType`. It can't look at the body of the message. The most common elements:

| Element | Example |
| --- | --- |
| Comparison: `=`, `<>`, `<`, `<=`, `>`, `>=` | `amount >= 1000` |
| Logic: `AND`, `OR`, `NOT`, and parentheses | `amount < 1000 AND (country = 'BE' OR country = 'NL')` |
| `IN` and `NOT IN` a list of strings | `country IN ('BE', 'NL', 'LU')` |
| `BETWEEN` two numbers | `amount BETWEEN 100 AND 999` |
| `LIKE` a pattern, `%` is any text, `_` is one character | `product LIKE 'rubber%'` |
| `IS NULL` and `IS NOT NULL` | `amount IS NULL` |
| Headers | `JMSPriority > 4`, `JMSCorrelationID = 'order-001'` |

The [Javadoc of the JMS `Message`](https://jakarta.ee/specifications/messaging/3.1/apidocs/jakarta.messaging/jakarta/jms/Message.html) describes the full syntax (scroll to "Message Selectors").

In Spring JMS, you set a selector with the `selector` attribute of a `@JmsListener`, or pass one when you receive with the `JmsTemplate` or the `JmsClient`, as the [JmsTemplate tutorial](../spring-jms-jmstemplate/README.md) does.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-message-selector
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── OrderListener.java
    │   │   ├── Sender.java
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
  <artifactId>spring-jms-message-selector</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-message-selector</name>
  <description>Spring JMS Message Selector Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-message-selector</url>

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

## Send Orders with Properties

The `Sender` sends the order number as the body of the message. The country and the amount go in the headers map of the `JmsClient`: they aren't JMS headers, so Spring sets them as JMS properties of the message. A property keeps the type of its value: `country` is a `String` property and `amount` an `int` property.

```java
package com.codenotfound.jms;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsClient;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsClient jmsClient;

  public Sender(JmsClient jmsClient) {
    this.jmsClient = jmsClient;
  }

  public void send(String order, String country, int amount) {
    LOGGER.info("sending order='{}' with country='{}' and amount='{}'", order, country, amount);
    // the headers become JMS properties of the message, so a selector can use them
    jmsClient.destination(OrderListener.ORDER_QUEUE)
        .send(order, Map.of("country", country, "amount", amount));
  }
}
```

## Select Orders in the Listeners

The `OrderListener` has three `@JmsListener` methods on the same queue, each with a selector:

```java
package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class OrderListener {

  public static final String ORDER_QUEUE = "order.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderListener.class);

  private final BlockingQueue<String> largeOrders = new LinkedBlockingQueue<>();
  private final BlockingQueue<String> beneluxOrders = new LinkedBlockingQueue<>();
  private final BlockingQueue<String> otherOrders = new LinkedBlockingQueue<>();

  @JmsListener(destination = ORDER_QUEUE, selector = "amount >= 1000")
  public void receiveLargeOrder(String order) {
    LOGGER.info("received large order='{}'", order);
    largeOrders.add(order);
  }

  @JmsListener(destination = ORDER_QUEUE,
      selector = "amount < 1000 AND country IN ('BE', 'NL', 'LU')")
  public void receiveBeneluxOrder(String order) {
    LOGGER.info("received Benelux order='{}'", order);
    beneluxOrders.add(order);
  }

  @JmsListener(destination = ORDER_QUEUE,
      selector = "amount < 1000 AND country NOT IN ('BE', 'NL', 'LU')")
  public void receiveOtherOrder(String order) {
    LOGGER.info("received other order='{}'", order);
    otherOrders.add(order);
  }

  public BlockingQueue<String> getLargeOrders() {
    return largeOrders;
  }

  public BlockingQueue<String> getBeneluxOrders() {
    return beneluxOrders;
  }

  public BlockingQueue<String> getOtherOrders() {
    return otherOrders;
  }
}
```

Every listener method gets its own listener container, with its own consumer on `order.q`. The broker checks each message against the selectors of the consumers and delivers it to one whose selector matches. The three selectors here don't overlap, and together they cover every order with a country and an amount:

```mermaid
flowchart TD
    S[Sender] --> Q[(order.q)]
    Q -- "amount >= 1000" --> L[receiveLargeOrder]
    Q -- "amount < 1000 AND country IN ('BE', 'NL', 'LU')" --> B[receiveBeneluxOrder]
    Q -- "amount < 1000 AND country NOT IN ('BE', 'NL', 'LU')" --> O[receiveOtherOrder]
```

When the selectors of two consumers match the same message, the broker still delivers it only once: a queue message goes to one consumer.

> [!NOTE]
> The type of a property matters. `amount >= 1000` compares numbers, so it only matches when `amount` is a numeric property. An order sent with the `String` property `amount = "2500"` matches none of the selectors above, only `amount = '2500'` would.

## Messages That No Selector Matches

What happens to a message without an `amount` property? In a selector, a property that a message doesn't have is `NULL`, and a comparison with `NULL` is never true: not `amount >= 1000`, and not `amount < 1000` either. None of our listeners gets the message, so it stays on the queue. It stays there until a consumer with a matching selector comes along, or until it expires, if the sender gave it a time to live.

So make sure that your selectors together cover every message that can arrive on the queue, or that another consumer takes the rest. In the test below, a `JmsTemplate.receiveSelected()` with the selector `amount IS NULL` picks up the stranded order.

> [!TIP]
> When the sender already knows which listener a message is for, a queue per kind of message is simpler than selectors on one queue. Selectors shine when the consumers decide what they want, or when the same messages are selected in different ways.

## Testing the Message Selectors

The `SpringJmsApplicationTest` sends an order for each listener, and checks that the right listener receives it. `testOrderWithoutAmountStaysOnQueue()` sends an order without properties with the `JmsTemplate`, checks that no listener receives it, and browses the queue with a [`QueueBrowser`](https://jakarta.ee/specifications/messaging/3.1/apidocs/jakarta.messaging/jakarta/jms/QueueBrowser.html): the order is still there. Then it receives the order with a selector that does match, and the queue is empty.

```java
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

2026-12-15T17:34:38.855+01:00  INFO 15904 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 1.066 seconds (process running for 2.033)
2026-12-15T17:34:41.400+01:00  INFO 15904 --- [           main] com.codenotfound.jms.Sender              : sending order='order-003' with country='US' and amount='25'
2026-12-15T17:34:41.409+01:00  INFO 15904 --- [ntContainer#0-1] com.codenotfound.jms.OrderListener       : received other order='order-003'
2026-12-15T17:34:41.412+01:00  INFO 15904 --- [           main] com.codenotfound.jms.Sender              : sending order='order-002' with country='NL' and amount='25'
2026-12-15T17:34:41.414+01:00  INFO 15904 --- [ntContainer#2-1] com.codenotfound.jms.OrderListener       : received Benelux order='order-002'
2026-12-15T17:34:41.418+01:00  INFO 15904 --- [           main] com.codenotfound.jms.Sender              : sending order='order-001' with country='BE' and amount='2500'
2026-12-15T17:34:41.419+01:00  INFO 15904 --- [ntContainer#1-1] com.codenotfound.jms.OrderListener       : received large order='order-001'
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.014 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

The test methods run in an order that JUnit picks. The thread names show that each order is received by another listener container. The order without amount has no log line: no listener received it.

In this tutorial you learned how to write message selectors on JMS properties, how to split the messages of one queue over several `@JmsListener` methods with them, and what happens to a message that no selector matches.

Next, send a message to many receivers at once with the [Spring JMS Topic Example](../spring-jms-topic/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
