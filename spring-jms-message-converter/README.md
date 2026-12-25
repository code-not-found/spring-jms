# Spring JMS Message Converter Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-message-converter/)._

This guide walks you through sending and receiving Java objects as JSON with [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html). You configure Spring's [`JacksonJsonMessageConverter`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/support/converter/JacksonJsonMessageConverter.html), and Spring Boot puts it on the `JmsTemplate` and the `@JmsListener` containers, so the rest of the code sends and receives plain Java objects.

## What You Will Build

You will build an application that sends an `Order` to a queue as a JSON text message, and a `@JmsListener` that receives it as an `Order` again. An automated test checks the round trip, what the message on the queue looks like, and that the converter refuses types it doesn't know.

## What You Need

* About 9 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker.

This tutorial builds on the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md). If you haven't read it yet, start there: it explains the project setup and the embedded broker of the test.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## What Is a Message Converter?

A JMS message has a body of a fixed kind: a `TextMessage` carries a `String`, a `BytesMessage` bytes, a `MapMessage` a map and an `ObjectMessage` a serialized Java object. A [`MessageConverter`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/support/converter/MessageConverter.html) converts between your objects and these messages, in two methods: `toMessage()` when you send, `fromMessage()` when you receive. `JmsTemplate.convertAndSend()` uses one, and so does a `@JmsListener` to turn the message into the type of the method parameter.

The default is the `SimpleMessageConverter`. It handles a `String`, a byte array, a `Map` and a `Serializable` object. A record that isn't `Serializable` fails when you send it:

```text
MessageConversionException: Cannot convert object of type [com.codenotfound.jms.Order] to JMS message. Supported message payloads are: String, byte array, Map<String,?>, Serializable object.
```

Making the record `Serializable` gets it on the queue as an `ObjectMessage`, but that is a dead end. Only a Java application with the same class can read the message, and deserializing a Java object from the outside is a known security risk. ActiveMQ therefore refuses to deserialize classes that you haven't trusted (with `spring.activemq.packages.trusted`), see [ObjectMessage](https://activemq.apache.org/components/classic/documentation/objectmessage):

```text
Forbidden class com.codenotfound.jms.Order! This class is not trusted to be serialized as ObjectMessage payload.
```

JSON doesn't have these problems: any client in any language can read and write it. Spring JMS comes with these converters:

| Converter | Converts |
| --- | --- |
| `SimpleMessageConverter` | `String`, byte array, `Map` and `Serializable` objects. The default. |
| `JacksonJsonMessageConverter` | Objects to and from JSON with Jackson 3. Replaces the deprecated `MappingJackson2MessageConverter` (Jackson 2). |
| `MarshallingMessageConverter` | Objects to and from XML with a Spring [`Marshaller`](https://docs.spring.io/spring-framework/reference/data-access/oxm.html), for example JAXB. |

You can also implement the `MessageConverter` interface yourself, for another format.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)
* Jackson 3.1 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-message-converter
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── JmsConfig.java
    │   │   ├── Order.java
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

Besides `spring-boot-starter-activemq`, the project uses `spring-boot-starter-jackson`. It brings Jackson 3 and makes Spring Boot create a `JsonMapper` bean, which you can configure with the [`spring.jackson.*` properties](https://docs.spring.io/spring-boot/reference/features/json.html#features.json.jackson). The [ActiveMQ tutorial](../spring-jms-activemq-hello-world/README.md#maven-setup) explains the other dependencies and the `quiet-tests` profile.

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
  <artifactId>spring-jms-message-converter</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-message-converter</name>
  <description>Spring JMS Message Converter Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-message-converter</url>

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
      <artifactId>spring-boot-starter-jackson</artifactId>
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

## The Order

The objects we send are orders, a record with three fields:

```java
package com.codenotfound.jms;

public record Order(String number, String product, int quantity) {
}
```

## Configure the JSON Message Converter

The `JmsConfig` class creates the `JacksonJsonMessageConverter` as a bean. When there is exactly one `MessageConverter` bean, Spring Boot sets it on the auto-configured [`JmsTemplate`](https://docs.spring.io/spring-boot/reference/messaging/jms.html#messaging.jms.sending) (and so also on the `JmsClient`, which Spring Boot builds on the `JmsTemplate`) and on the [`@JmsListener` container factory](https://docs.spring.io/spring-boot/reference/messaging/jms.html#messaging.jms.receiving). We don't need to create these ourselves.

```java
package com.codenotfound.jms;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.support.converter.JacksonJsonMessageConverter;
import org.springframework.jms.support.converter.MessageType;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class JmsConfig {

  public static final String TYPE_ID_PROPERTY = "_type";

  @Bean
  JacksonJsonMessageConverter jacksonJsonMessageConverter(JsonMapper jsonMapper) {
    JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(jsonMapper);
    // send the JSON as a TextMessage instead of a BytesMessage
    converter.setTargetType(MessageType.TEXT);
    // the JMS property that tells the receiver which type the JSON is
    converter.setTypeIdPropertyName(TYPE_ID_PROPERTY);
    // a short type id instead of the Java class name
    converter.setTypeIdMappings(Map.of("order", Order.class));
    // trust no packages, so only the type ids above are accepted
    converter.setTrustedPackages();
    return converter;
  }
}
```

We pass the `JsonMapper` bean of Spring Boot to the converter, so the `spring.jackson.*` properties apply to the JSON in our messages too. Then:

* `setTargetType(MessageType.TEXT)` sends the JSON in a `TextMessage`. The default is a `BytesMessage`; a text message is easier to read in the broker console and in other clients.
* `setTypeIdPropertyName("_type")` adds a JMS property with the type of the object to each message. The JSON itself doesn't say that it is an order, so the receiving converter needs this property to know which class to create. Without it, the converter can send but not receive.
* `setTypeIdMappings(...)` puts the short id `order` in the property instead of the class name `com.codenotfound.jms.Order`. The sender and the receiver then agree on a name, not on a Java class: they can be different applications, with different classes.
* `setTrustedPackages()` without arguments trusts no package at all. When a message comes in with a type id that isn't one of the mappings, the converter treats it as a class name, but only loads the class when its package is trusted. Without this call every package is trusted, and a sender could make the receiver load any class of its classpath. To accept class names instead of mappings, trust your own package, for example `setTrustedPackages("com.codenotfound.jms")`: it has to be the exact package, subpackages aren't included.

> [!NOTE]
> `setTrustedPackages()` came with Spring Framework 7.0.8, also on the deprecated `MappingJackson2MessageConverter`. It is opt-in: as long as you don't call it, the converter loads any class name a message carries.

## Send and Receive Orders

Thanks to the converter, the `Sender` passes an `Order` to `convertAndSend()`:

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

  public void send(Order order) {
    LOGGER.info("sending order='{}'", order);
    jmsTemplate.convertAndSend(Receiver.ORDER_QUEUE, order);
  }
}
```

And the `Receiver` takes an `Order` as parameter of its `@JmsListener` method. It keeps the orders it receives in a `BlockingQueue`, so the test can check them:

```java
package com.codenotfound.jms;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class Receiver {

  public static final String ORDER_QUEUE = "order.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(Receiver.class);

  private final BlockingQueue<Order> orders = new LinkedBlockingQueue<>();

  @JmsListener(destination = ORDER_QUEUE)
  public void receive(Order order) {
    LOGGER.info("received order='{}'", order);
    orders.add(order);
  }

  public BlockingQueue<Order> getOrders() {
    return orders;
  }
}
```

## Testing the Message Converter

The `SpringJmsApplicationTest` has three tests:

* `testReceiveOrder()` sends an order and checks that the `Receiver` gets an equal `Order`.
* `testOrderIsSentAsJson()` sends an order to a queue without a listener, and receives the raw JMS message with `JmsTemplate.receive()`. It is a `TextMessage` with the order as JSON, and the `_type` property says `order`. The test sets `spring.jms.template.receive-timeout`, so a missing message fails the test instead of blocking it.
* `testUnknownTypeIsRefused()` hands the converter a message with the type id `java.lang.ProcessBuilder`, a class an attacker would like to see created. The converter refuses it, because its package isn't trusted.

```java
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

2026-12-15T17:25:54.354+01:00  INFO 48404 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 1.029 seconds (process running for 1.833)
2026-12-15T17:25:54.762+01:00  INFO 48404 --- [           main] com.codenotfound.jms.Sender              : sending order='Order[number=order-001, product=rubber duck, quantity=3]'
2026-12-15T17:25:54.857+01:00  INFO 48404 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received order='Order[number=order-001, product=rubber duck, quantity=3]'
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.912 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

In this tutorial you learned why the default message converter is not a good fit for your own objects, how to send and receive objects as JSON with the `JacksonJsonMessageConverter`, and how type id mappings and trusted packages control which types a message can turn into.

Next, receive only the messages you are interested in with the [Spring JMS Message Selector Example](../spring-jms-message-selector/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
