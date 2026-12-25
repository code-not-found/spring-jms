# Spring JMS Listener Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-listener/)._

This guide walks you through the message listener containers of [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html): the machinery that receives messages for your `@JmsListener` methods. You will see the two container types, how Spring Boot creates and configures them, how to add a second container factory, and how to register a plain JMS `MessageListener` without an annotation.

## What You Will Build

You will build an application in which an **order** listener receives an order and sends a status to two queues. One status queue is consumed by a `@JmsListener` on a *simple* listener container, the other one by a JMS `MessageListener` that is registered in code. An automated test checks that both statuses arrive and that every listener runs in the container you expect, against an embedded ActiveMQ broker.

## What You Need

* About 10 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker.

This tutorial builds on the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md). Start there if you are new to Spring JMS.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## What is a Spring JMS Listener Container?

Receiving JMS messages asynchronously takes more than a method: someone has to open a connection and a session, create a consumer on the destination, wait for messages on one or more threads, call your code, acknowledge the message (or roll back when your code throws an exception), and reconnect when the broker goes away. In Spring JMS, a **message listener container** does all of that. You only write the listener.

For every `@JmsListener` method, Spring creates a container with a **listener container factory**. Spring JMS has two container types, as described in the [Spring reference documentation](https://docs.spring.io/spring-framework/reference/integration/jms/using.html#jms-mdp):

| | `DefaultMessageListenerContainer` | `SimpleMessageListenerContainer` |
| --- | --- | --- |
| Factory | `DefaultJmsListenerContainerFactory` | `SimpleJmsListenerContainerFactory` |
| How it receives | Its own threads call `receive()` in a loop (polling) | It registers the listener with the JMS provider, whose threads call it (push) |
| Number of consumers | Adapts between a minimum and a maximum, based on the load | Fixed, set at startup |
| Transactions | Local JMS transactions and external (XA) transaction managers | Local JMS transactions only |
| Broker failure | Recovers: it reconnects and starts consuming again | Depends on the JMS provider |

The `DefaultMessageListenerContainer` is the one to use in almost all cases, and it's what Spring Boot configures by default. The `SimpleMessageListenerContainer` is lighter, which can suit a provider that runs listeners on its own threads.

The flow we build:

```mermaid
flowchart TD
    S[Sender] -- order --> O[(order.q)]
    O --> OR["OrderReceiver<br/>@JmsListener, default container"]
    OR -- Accepted --> S1[(status1.q)]
    OR -- Accepted --> S2[(status2.q)]
    S1 --> SR["StatusReceiver<br/>@JmsListener, simple container"]
    S2 --> SML["StatusMessageListener<br/>MessageListener registered in code, default container"]
```

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-listener
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── ListenerConfig.java
    │   │   ├── OrderReceiver.java
    │   │   ├── Sender.java
    │   │   ├── SpringJmsApplication.java
    │   │   ├── StatusMessageListener.java
    │   │   └── StatusReceiver.java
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
  <artifactId>spring-jms-listener</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-listener</name>
  <description>Spring JMS Listener Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-listener</url>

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

## Configure the Default Listener Container Factory

Spring Boot creates a `DefaultJmsListenerContainerFactory` bean named `jmsListenerContainerFactory`. A `@JmsListener` without a `containerFactory` attribute uses it. You configure it with the `spring.jms.listener.*` properties:

```yaml
spring:
  activemq:
    broker-url: tcp://localhost:61616
  jms:
    listener:
      # the default container factory starts 3 consumers per listener, and up to 10 when busy
      min-concurrency: 3
      max-concurrency: 10

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

* `min-concurrency` and `max-concurrency` set the number of consumers of every container the factory creates. Each consumer receives on its own thread. The container starts with 3 consumers per listener, and adds consumers, up to 10, while there are more messages than the consumers can handle. When the load drops, it removes the extra consumers again.
* Other properties set the acknowledge mode (`session.acknowledge-mode`), transacted sessions (`session.transacted`), the receive timeout of the polling loop (`receive-timeout`, 1 second by default) and whether the containers start with the application (`auto-startup`). See the [Spring Boot application properties](https://docs.spring.io/spring-boot/appendix/application-properties/index.html#appendix.application-properties.integration) for the complete list.

> [!NOTE]
> More consumers on a queue means messages are processed in parallel, so they are no longer processed in the order in which they were sent. A single `@JmsListener` can also override the concurrency of its factory with its `concurrency` attribute, for example `concurrency = "1"`.

The `Sender` sends an order to the `order.q` queue with the `JmsTemplate`:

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

  public void sendOrder(String order) {
    LOGGER.info("sending order='{}'", order);
    jmsTemplate.convertAndSend(OrderReceiver.ORDER_QUEUE, order);
  }
}
```

The `OrderReceiver` listens to `order.q` with the default factory. It sends the status `Accepted` to two other queues. The `id` attribute gives the listener container a name: we use it in the test to look the container up, and the default container also uses it as the name of its threads.

```java
package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrderReceiver {

  public static final String ORDER_QUEUE = "order.q";
  public static final String STATUS1_QUEUE = "status1.q";
  public static final String STATUS2_QUEUE = "status2.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderReceiver.class);

  private final JmsTemplate jmsTemplate;

  public OrderReceiver(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  // no containerFactory: uses the jmsListenerContainerFactory of Spring Boot
  @JmsListener(id = "order", destination = ORDER_QUEUE)
  public void receiveOrder(String order) {
    LOGGER.info("received order='{}'", order);
    jmsTemplate.convertAndSend(STATUS1_QUEUE, "Accepted");
    jmsTemplate.convertAndSend(STATUS2_QUEUE, "Accepted");
  }
}
```

## Add a Second Container Factory

The `StatusReceiver` listens to `status1.q`, but in a `SimpleMessageListenerContainer`. Its `containerFactory` attribute names the factory to use: `simpleJmsListenerContainerFactory`.

```java
package com.codenotfound.jms;

import java.util.concurrent.CountDownLatch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class StatusReceiver {

  private static final Logger LOGGER = LoggerFactory.getLogger(StatusReceiver.class);

  private final CountDownLatch latch = new CountDownLatch(1);

  public CountDownLatch getLatch() {
    return latch;
  }

  @JmsListener(id = "status1", destination = OrderReceiver.STATUS1_QUEUE,
      containerFactory = "simpleJmsListenerContainerFactory")
  public void receiveStatus(String status) {
    LOGGER.info("received status='{}'", status);
    latch.countDown();
  }
}
```

We create that factory ourselves, in the `ListenerConfig` class below. Spring Boot helps with a `SimpleJmsListenerContainerFactoryConfigurer` bean, which applies the same settings to the factory as to its own factory: the message converter, the destination resolver, and the `spring.jms.*` properties that a simple container supports. The concurrency properties don't apply: a simple container has a fixed number of consumers, one by default.

Spring Boot wraps the connection factory of the broker in a `CachingConnectionFactory` for the `JmsTemplate`. A listener container should not use that wrapper: it keeps its own connection open, and caching its consumers would get in the way of the container's own handling of them. [`ConnectionFactoryUnwrapper.unwrapCaching()`](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/jms/ConnectionFactoryUnwrapper.html) gives us the connection factory without the wrapper, which is also what Spring Boot uses for its own factory.

## Register a Listener in Code

Not every listener has to be an annotated method. The `StatusMessageListener` implements the plain JMS [`MessageListener`](https://jakarta.ee/specifications/messaging/3.1/apidocs/jakarta.messaging/jakarta/jms/MessageListener.html) interface: its `onMessage()` method gets the raw JMS `Message`, so it checks the message type and reads the text itself.

```java
package com.codenotfound.jms;

import java.util.concurrent.CountDownLatch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageListener;
import jakarta.jms.TextMessage;

@Component
public class StatusMessageListener implements MessageListener {

  private static final Logger LOGGER = LoggerFactory.getLogger(StatusMessageListener.class);

  private final CountDownLatch latch = new CountDownLatch(1);

  public CountDownLatch getLatch() {
    return latch;
  }

  @Override
  public void onMessage(Message message) {
    if (message instanceof TextMessage textMessage) {
      try {
        // replace the line breaks, so a message can't add fake lines to the log
        String status = textMessage.getText().replaceAll("[\r\n]", "_");
        LOGGER.info("received status='{}'", status);
        latch.countDown();
      } catch (JMSException e) {
        LOGGER.error("unable to read the message text", e);
      }
    } else {
      LOGGER.error("received unsupported message type='{}'", message.getClass().getName());
    }
  }
}
```

The text of a message comes from outside the application, so the listener replaces the line breaks in it before it logs the text. Otherwise a message with a line break could add a fake line to the log: this is called [log injection](https://community.owasp.org/attacks/Log_Injection), and SonarQube reports it as rule S5145.

To register it, `ListenerConfig` implements `JmsListenerConfigurer`. In `configureJmsListeners()`, a `SimpleJmsListenerEndpoint` describes the listener (its id, the destination and the `MessageListener`), and the registrar creates the container for it, just like it does for a `@JmsListener` method. Without a container factory, the registrar uses the default one: `jmsListenerContainerFactory`.

```java
package com.codenotfound.jms;

import org.springframework.boot.jms.ConnectionFactoryUnwrapper;
import org.springframework.boot.jms.autoconfigure.SimpleJmsListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.annotation.JmsListenerConfigurer;
import org.springframework.jms.config.JmsListenerEndpointRegistrar;
import org.springframework.jms.config.SimpleJmsListenerContainerFactory;
import org.springframework.jms.config.SimpleJmsListenerEndpoint;

import jakarta.jms.ConnectionFactory;

@Configuration
public class ListenerConfig implements JmsListenerConfigurer {

  private final StatusMessageListener statusMessageListener;

  public ListenerConfig(StatusMessageListener statusMessageListener) {
    this.statusMessageListener = statusMessageListener;
  }

  @Bean
  public SimpleJmsListenerContainerFactory simpleJmsListenerContainerFactory(
      SimpleJmsListenerContainerFactoryConfigurer configurer,
      ConnectionFactory connectionFactory) {
    SimpleJmsListenerContainerFactory factory = new SimpleJmsListenerContainerFactory();
    // applies the spring.jms.* properties, and the connection factory without the caching wrapper
    configurer.configure(factory, ConnectionFactoryUnwrapper.unwrapCaching(connectionFactory));
    return factory;
  }

  @Override
  public void configureJmsListeners(JmsListenerEndpointRegistrar registrar) {
    SimpleJmsListenerEndpoint endpoint = new SimpleJmsListenerEndpoint();
    endpoint.setId("status2");
    endpoint.setDestination(OrderReceiver.STATUS2_QUEUE);
    endpoint.setMessageListener(statusMessageListener);
    // no container factory: uses the jmsListenerContainerFactory of Spring Boot
    registrar.registerEndpoint(endpoint);
  }
}
```

## Testing the Listeners

The `SpringJmsApplicationTest` has two tests:

* `testReceiveStatuses()` sends an order, and waits for the latches of the `StatusReceiver` and the `StatusMessageListener`. Both statuses only arrive when the order listener did its work too.
* `testListenerContainers()` looks up the containers by their id in the `JmsListenerEndpointRegistry`, the bean that holds all listener containers. It checks the container type of each listener, and the concurrency that the properties set on the default container.

```java
package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.listener.DefaultMessageListenerContainer;
import org.springframework.jms.listener.SimpleMessageListenerContainer;

// vm:// starts an embedded broker inside the test JVM, so no broker needs to be running
@SpringBootTest(properties = "spring.activemq.broker-url=vm://localhost?broker.persistent=false")
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private StatusReceiver statusReceiver;

  @Autowired
  private StatusMessageListener statusMessageListener;

  @Autowired
  private JmsListenerEndpointRegistry registry;

  @Test
  void testReceiveStatuses() throws Exception {
    sender.sendOrder("order-001");

    assertThat(statusReceiver.getLatch().await(10, TimeUnit.SECONDS)).isTrue();
    assertThat(statusMessageListener.getLatch().await(10, TimeUnit.SECONDS)).isTrue();
  }

  @Test
  void testListenerContainers() {
    assertThat(registry.getListenerContainer("order"))
        .isInstanceOfSatisfying(DefaultMessageListenerContainer.class, container -> {
          assertThat(container.getConcurrentConsumers()).isEqualTo(3);
          assertThat(container.getMaxConcurrentConsumers()).isEqualTo(10);
        });
    assertThat(registry.getListenerContainer("status1"))
        .isInstanceOf(SimpleMessageListenerContainer.class);
    assertThat(registry.getListenerContainer("status2"))
        .isInstanceOf(DefaultMessageListenerContainer.class);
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

2026-12-15T17:13:15.576+01:00  INFO 42840 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 1.139 seconds (process running for 2.226)
2026-12-15T17:13:16.074+01:00  INFO 42840 --- [           main] com.codenotfound.jms.Sender              : sending order='order-001'
2026-12-15T17:13:16.094+01:00  INFO 42840 --- [        order-1] com.codenotfound.jms.OrderReceiver       : received order='order-001'
2026-12-15T17:13:16.097+01:00  INFO 42840 --- [ Session Task-1] com.codenotfound.jms.StatusReceiver      : received status='Accepted'
2026-12-15T17:13:16.098+01:00  INFO 42840 --- [      status2-3] c.c.jms.StatusMessageListener            : received status='Accepted'
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.139 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

The thread names show the difference between the containers:

* `order-1` and `status2-3` are threads of a `DefaultMessageListenerContainer`. The container names them after the listener id, and the number is the consumer: `status2` has 3 consumers, and the third one happened to receive the message.
* `Session Task-1` is a thread of ActiveMQ: the `SimpleMessageListenerContainer` registered the `StatusReceiver` with the JMS provider, and ActiveMQ calls it.

In this tutorial you learned how the listener containers behind `@JmsListener` work, how to configure the default container factory with Spring Boot properties, how to create a second container factory, and how to register a JMS `MessageListener` in code.

Next, see what a listener method itself can do in the [Spring JMS Annotations Example](../spring-jms-annotations/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
