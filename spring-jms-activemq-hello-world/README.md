# Spring JMS ActiveMQ Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-activemq-hello-world/)._

This guide walks you through the process of sending and receiving a message with [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html), [Apache ActiveMQ](https://activemq.apache.org/), [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/). It is the starting point for the other tutorials in this repository, so it is a good place to begin if you are new to Spring JMS.

## What You Will Build

You will build an application with a **sender** that sends a message to an ActiveMQ queue and a **receiver** that consumes it. An automated test proves that the message makes the round trip, using an embedded ActiveMQ broker. You will also run the application against a real ActiveMQ broker that Spring Boot starts for you in Docker.

## What You Need

* About 15 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else for the test: the Maven wrapper downloads Maven for you, and the test starts its own embedded broker, so you don't need to install Maven or ActiveMQ.
* [Docker](https://docs.docker.com/get-docker/), only if you want to run the application against a real broker.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## What is Spring JMS?

The [Jakarta Messaging](https://jakarta.ee/specifications/messaging/) API, still best known as JMS (Java Message Service), is the standard Java API to send messages to and receive messages from a message broker. Spring JMS, part of the Spring Framework, **simplifies the use of the JMS API**, much like Spring's JDBC support does for the JDBC API. It takes care of the low-level details: opening and closing connections and sessions, converting objects to messages, and running the threads that wait for messages.

[Apache ActiveMQ](https://activemq.apache.org/components/classic/) (also called ActiveMQ "Classic") is a popular open source message broker that supports JMS. Its successor, Apache Artemis, is covered in the [next tutorial](../spring-jms-artemis-hello-world/README.md).

To show how Spring JMS works, let's create a simple Hello World example.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache ActiveMQ 6.3 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-activemq-hello-world
├── .mvn/wrapper/maven-wrapper.properties
├── compose.yaml
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/jms
    │   │   ├── Receiver.java
    │   │   ├── Sender.java
    │   │   └── SpringJmsApplication.java
    │   └── resources
    │       └── application.yml
    └── test
        ├── java/com/codenotfound/jms
        │   ├── DockerComposeTest.java
        │   └── SpringJmsApplicationTest.java
        └── resources
            └── logback-test.xml
```

## Maven Setup

We build and run our example using **Maven**. You do not need to install it: the project contains the [Maven wrapper](https://maven.apache.org/tools/wrapper/) (`mvnw` and `mvnw.cmd`) that downloads the right Maven version for you. The only thing you need is a **JDK**. This example uses **Java 25**, the current long-term support (LTS) release. You can download a free, open source build from [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=25).

> [!NOTE]
> Spring Boot 4 runs on Java 17 and higher. If you are not on Java 25 yet, change the `java.version` property in the `pom.xml` to the version you have installed (for example `17` or `21`). The example builds and its tests pass on Java 17 as well.

Let's use [Spring Initializr](https://start.spring.io/) to generate our Maven project. The below link opens Spring Initializr with all the options of this example already filled in. The selected dependencies are **Spring for Apache ActiveMQ 5** and **Docker Compose Support**.

**[Open the pre-filled Spring Initializr form](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.1&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-jms-activemq-hello-world&name=spring-jms-activemq-hello-world&description=Spring%20JMS%20ActiveMQ%20Example&packageName=com.codenotfound.jms&dependencies=activemq,docker-compose)**

Click `Generate` to generate and download the Spring Boot project template. At the root of the project, you'll find a `pom.xml` file which is the XML representation of the Maven project.

To avoid having to manage the version compatibility of the different Spring dependencies, we inherit the defaults from the `spring-boot-starter-parent` parent POM.

The project contains [Spring Boot Starters](https://docs.spring.io/spring-boot/reference/using/build-systems.html#using.build-systems.starters) and other dependencies that Spring Boot manages for us:

* `spring-boot-starter-activemq` brings in Spring JMS, the ActiveMQ client and the Spring Boot auto-configuration for both. The ActiveMQ client is version 6.3, the version Spring Boot 4.2 manages.
* `spring-boot-docker-compose` lets Spring Boot start the broker of the `compose.yaml` file when you run the application. It is `optional` and has the `runtime` scope, so it is left out of the jar you build and only used during development.
* `spring-boot-starter-activemq-test` is a test-scoped starter. It includes the libraries to test Spring Boot applications: [JUnit](https://junit.org/), [AssertJ](https://assertj.github.io/doc/) and [Mockito](https://site.mockito.org/).
* `activemq-broker` is the ActiveMQ broker itself. We add it in the `test` scope, which gives our test an **embedded broker** that runs inside the test JVM. It is not part of the Initializr project, add it by hand.
* `testcontainers-junit-jupiter` is only used to skip the Docker Compose test when Docker is not available. More on that [below](#run-the-application-against-activemq-in-docker).

In the plugins section, you'll find the [Spring Boot Maven Plugin](https://docs.spring.io/spring-boot/maven-plugin/): `spring-boot-maven-plugin`. It allows us to build a single, runnable "uber-jar". This is a convenient way to execute and transport code. Also, the plugin allows you to start the example via a Maven command.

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
  <artifactId>spring-jms-activemq-hello-world</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-activemq-hello-world</name>
  <description>Spring JMS ActiveMQ Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-activemq-hello-world</url>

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
      <artifactId>spring-boot-docker-compose</artifactId>
      <scope>runtime</scope>
      <optional>true</optional>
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
    <dependency>
      <groupId>org.testcontainers</groupId>
      <artifactId>testcontainers-junit-jupiter</artifactId>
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

The `quiet-tests` profile at the bottom is not needed for Spring JMS. On Java 24 and newer it passes two JVM options to the tests, which hide warnings that are not caused by our code: Mockito's agent being loaded dynamically and the class data sharing warning that comes with it. The profile only activates on Java 24 and newer. All examples in this repository contain it.

## Spring Boot Setup

We use Spring Boot so that we have a Spring JMS application that you can "just run". Start by creating a `SpringJmsApplication` class. It contains the `main()` method that uses Spring Boot's `SpringApplication.run()` to launch the application.

> [!NOTE]
> `@SpringBootApplication` is a convenience annotation that adds `@Configuration`, `@EnableAutoConfiguration`, and `@ComponentScan`.

For more information on Spring Boot, check the [Spring Boot getting started guide](https://spring.io/guides/gs/spring-boot/).

```java
package com.codenotfound.jms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SpringJmsApplication {

  public static void main(String[] args) {
    SpringApplication.run(SpringJmsApplication.class, args);
  }
}
```

Spring Boot **auto-configures Spring JMS** for us. Because Spring JMS and the ActiveMQ client are on the classpath, Spring Boot creates the beans we need with sensible defaults, so we don't write any JMS configuration code. It also enables the `@JmsListener` support, so we don't need the `@EnableJms` annotation. The table shows the main beans Spring Boot creates, what uses them and which properties configure them:

| Bean created by Spring Boot | Used by | Configured by |
| --- | --- | --- |
| `ActiveMQConnectionFactory`, wrapped in a `CachingConnectionFactory` | the `JmsTemplate`, to open connections to the broker | `spring.activemq.*` (broker URL, user, password) and `spring.jms.cache.*` |
| `JmsTemplate` | our `Sender`, to send messages | `spring.jms.template.*` (for example a default destination) |
| `DefaultJmsListenerContainerFactory` | every `@JmsListener` method, like the one in our `Receiver` | `spring.jms.listener.*` (for example the concurrency) |

The `CachingConnectionFactory` keeps the JMS session (and its message producer) open between sends, so the `JmsTemplate` doesn't open a new connection for every message it sends. The listener container keeps its connection open by itself, so Spring Boot gives it the plain `ActiveMQConnectionFactory`.

Create an `application.yml` [YAML](https://yaml.org/) properties file under `src/main/resources`. The properties under `spring.activemq` are [picked up by Spring Boot](https://docs.spring.io/spring-boot/reference/messaging/jms.html#messaging.jms.activemq) to configure the `ActiveMQConnectionFactory`.

```yaml
spring:
  activemq:
    # the broker to connect to, unless Docker Compose starts one
    broker-url: tcp://localhost:61616

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

This is what the properties do:

* `spring.activemq.broker-url` is the address of the broker: `tcp://localhost:61616` is a broker on your own machine, on the default port of ActiveMQ. If the broker requires a login, also set `spring.activemq.user` and `spring.activemq.password`. When you run the application with Docker Compose (see [below](#run-the-application-against-activemq-in-docker)), Spring Boot ignores this URL and connects to the broker in the container instead.
* The `logging` levels hide the log messages of the libraries we use (`WARN`), and show the `INFO` messages of our own code.
* We don't set any `spring.jms.*` properties, so the `JmsTemplate` and the listener container factory use their defaults.

> [!IMPORTANT]
> Always set the broker URL. Without it, Spring Boot uses `vm://localhost?broker.persistent=false`, which starts an embedded broker inside the application, unless you set `spring.activemq.embedded.enabled` to `false`. Our application doesn't have the broker on its classpath, so it would fail to connect with "Transport scheme NOT recognized: [vm]".

## Create a Spring JMS Message Producer

For sending messages we use the [`JmsTemplate`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/core/JmsTemplate.html). The template takes care of the creation and release of the JMS resources (connections, sessions and producers) when sending or synchronously receiving messages.

In the below `Sender` class, the `JmsTemplate` is injected through the constructor. Because we marked the class with `@Component`, Spring finds it during component scanning and creates the bean for us.

We use the `convertAndSend()` method, which converts the given object to a JMS message and sends it to the `helloworld.q` queue. The type of JMS message depends on the type of the object: for a `String`, the default `SimpleMessageConverter` creates a `TextMessage`. The queue name is a constant so that it can be shared by the sender and the receiver.

```java
package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class Sender {

  public static final String HELLOWORLD_QUEUE = "helloworld.q";

  private static final Logger LOGGER = LoggerFactory.getLogger(Sender.class);

  private final JmsTemplate jmsTemplate;

  public Sender(JmsTemplate jmsTemplate) {
    this.jmsTemplate = jmsTemplate;
  }

  public void send(String message) {
    LOGGER.info("sending message='{}'", message);
    jmsTemplate.convertAndSend(HELLOWORLD_QUEUE, message);
  }
}
```

> [!NOTE]
> We don't create the queue anywhere. ActiveMQ creates a queue the first time a producer or a consumer uses it.

For more on sending messages, see the [Spring JMS JmsTemplate Example](../spring-jms-jmstemplate/README.md).

## Create a Spring JMS Message Consumer

Like with any messaging-based application, you need to create a receiver that handles the messages that have been sent. The `Receiver` is nothing more than a simple POJO that defines a method for receiving messages. In this guide we named the method `receive()`, but you can name it anything you like.

The [`@JmsListener`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jms/annotation/JmsListener.html) annotation creates a message listener container behind the scenes for the annotated method, using the `DefaultJmsListenerContainerFactory` that Spring Boot created. The `destination` attribute specifies the queue to listen to. Spring converts the `TextMessage` back to a `String` before it calls our method.

For test purposes, we also add a `CountDownLatch`. This allows the POJO to signal that a message is received. This is something you are not likely to implement in a production application.

```java
package com.codenotfound.jms;

import java.util.concurrent.CountDownLatch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
public class Receiver {

  private static final Logger LOGGER = LoggerFactory.getLogger(Receiver.class);

  private final CountDownLatch latch = new CountDownLatch(1);

  public CountDownLatch getLatch() {
    return latch;
  }

  @JmsListener(destination = Sender.HELLOWORLD_QUEUE)
  public void receive(String message) {
    LOGGER.info("received message='{}'", message);
    latch.countDown();
  }
}
```

For more on receiving messages, see the [Spring JMS Listener Example](../spring-jms-listener/README.md).

## Testing the Spring JMS Template & Listener

A basic `SpringJmsApplicationTest` is provided to verify that we are able to send and receive a message to and from ActiveMQ. It contains a `testReceive()` test case that uses the `Sender` bean to send a message to the `helloworld.q` queue.

We then wait (for a maximum of 10 seconds) for the `CountDownLatch` of the `Receiver` to be lowered from 1 to 0, as this indicates that a message was processed by the `receive()` method.

The test doesn't need a running broker. It overrides the broker URL with `vm://localhost?broker.persistent=false`. With this URL the ActiveMQ client starts an **embedded broker** inside the test JVM, which keeps its messages in memory (`broker.persistent=false`). This works because the broker itself, `activemq-broker`, is on the test classpath. Both the `JmsTemplate` and the listener connect to it.

```java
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
```

In order to run the tests, open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build during which a Hello World message is sent and received using ActiveMQ. The project has a second test, the `DockerComposeTest`, which we cover in the next section. It runs first here; without Docker it is skipped.

```text
[INFO] Running com.codenotfound.jms.DockerComposeTest
...
2026-12-15T16:50:28.022+01:00  INFO 44368 --- [           main] com.codenotfound.jms.Sender              : sending message='Hello Spring JMS ActiveMQ in Docker!'
2026-12-15T16:50:28.051+01:00  INFO 44368 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received message='Hello Spring JMS ActiveMQ in Docker!'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.734 s -- in com.codenotfound.jms.DockerComposeTest
[INFO] Running com.codenotfound.jms.SpringJmsApplicationTest

  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.2.1)

2026-12-15T16:50:29.332+01:00  INFO 44368 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 0.266 seconds (process running for 7.909)
2026-12-15T16:50:29.338+01:00  INFO 44368 --- [           main] com.codenotfound.jms.Sender              : sending message='Hello Spring JMS ActiveMQ!'
2026-12-15T16:50:29.372+01:00  INFO 44368 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received message='Hello Spring JMS ActiveMQ!'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.311 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

The message is sent on the `main` thread of the test and received on a thread of the listener container (`...ntContainer#0-1` is the end of `JmsListenerEndpointContainer#0-1`).

## Run the Application Against ActiveMQ in Docker

The test uses an embedded broker, which is ideal for testing. To see the application work with a real ActiveMQ broker, we let Spring Boot start one in Docker. The `compose.yaml` file in the project root describes the broker: the official [ActiveMQ image](https://hub.docker.com/r/apache/activemq) in the version that matches the client Spring Boot manages.

```yaml
services:
  activemq:
    image: apache/activemq:6.3.3
    ports:
      - "61616"
```

The port is `"61616"` without a host port, so Docker maps the broker port to a free port on your machine. That way, it doesn't clash with a broker that already runs on port 61616.

When the application starts, the [Docker Compose support](https://docs.spring.io/spring-boot/reference/features/dev-services.html#features.dev-services.docker-compose) of Spring Boot:

1. Finds the `compose.yaml` file in the working directory and runs `docker compose up`.
2. Recognizes the `activemq` service by its image name (`apache/activemq`), and waits until the broker port accepts connections.
3. Creates the connection details for the `ActiveMQConnectionFactory` from the service: the broker URL with the mapped port. They take precedence over the `spring.activemq.*` properties.
4. Runs `docker compose stop` when the application stops.

Start Docker, then start the application with the Spring Boot Maven plugin:

```bash
./mvnw spring-boot:run
```

The application starts and waits for messages on the `helloworld.q` queue. The ActiveMQ image comes with a command line tool that can send messages, so let's use it to send a message from a second command prompt:

```bash
docker compose exec activemq activemq producer --destination queue://helloworld.q --messageCount 1 --message Hello
```

The `Receiver` of the running application logs the message:

```text
2026-12-15T16:50:44.915+01:00  INFO 4380 --- [           main] c.codenotfound.jms.SpringJmsApplication  : Started SpringJmsApplication in 3.949 seconds (process running for 4.198)
2026-12-15T16:50:48.010+01:00  INFO 4380 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received message='Hello'
```

> [!NOTE]
> The `activemq` script splits the `--message` text on spaces, so send a single word.

Stop the application with `Ctrl+C`. The broker container stops too. `docker compose down` removes it.

> [!TIP]
> No Docker? Run `./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false` to turn the Docker Compose support off. The application then connects to a broker on `tcp://localhost:61616`. As long as no broker runs there, the listener container logs a "Could not refresh JMS Connection" error and tries again every 5 seconds. [Run ActiveMQ Locally](../docs/run-activemq-locally.md) describes the ways to start one.

### Test the Docker Compose Setup

Spring Boot doesn't use the `compose.yaml` file in tests, so the `SpringJmsApplicationTest` keeps using the embedded broker. To check that the application also works with the broker of the `compose.yaml` file, the `DockerComposeTest` turns the Docker Compose support on with the `spring.docker.compose.skip.in-tests` property. It checks that the broker URL points to the container (`tcp://127.0.0.1:` followed by the port Docker mapped), not to the one of the `application.yml`, and then sends and receives a message.

```java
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
```

`@Testcontainers(disabledWithoutDocker = true)` comes from [Testcontainers](https://java.testcontainers.org/test_framework_integration/junit_5/): it skips the test when Docker is not running, so the build stays green on a machine without Docker. We don't use Testcontainers for anything else.

Testcontainers checks whether Docker is available before Spring Boot configures the logging, so its log messages would ignore the levels in our `application.yml`. The `logback-test.xml` file under `src/test/resources` sets the same levels from the start:

```xml
<configuration>
  <include resource="org/springframework/boot/logging/logback/defaults.xml" />
  <include resource="org/springframework/boot/logging/logback/console-appender.xml" />

  <root level="WARN">
    <appender-ref ref="CONSOLE" />
  </root>
  <logger name="com.codenotfound" level="INFO" />
</configuration>
```

In this getting started tutorial you learned how to send and receive a message with a Spring `JmsTemplate` and a `@JmsListener`, how to test them with an embedded ActiveMQ broker, and how to run the application against a broker in Docker.

Next, do the same with Apache Artemis in the [Spring JMS Artemis Example](../spring-jms-artemis-hello-world/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
