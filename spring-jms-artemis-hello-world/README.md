# Spring JMS Artemis Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-jms-artemis-hello-world/)._

This guide walks you through the process of sending and receiving a message with [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html), [Apache Artemis](https://artemis.apache.org/), [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/). It is the same Hello World as the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md), but with Artemis as the broker. Only the broker-specific parts change, so this guide focuses on those.

## What You Will Build

You will build an application with a **sender** that sends a message to an Artemis queue and a **receiver** that consumes it. An automated test proves that the message makes the round trip, using an embedded Artemis server. You will also run the application against a real Artemis broker that Spring Boot starts for you in Docker.

## What You Need

* About 11 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else for the test: the Maven wrapper downloads Maven for you, and the test starts its own embedded Artemis server, so you don't need to install Maven or Artemis.
* [Docker](https://docs.docker.com/get-docker/), only if you want to run the application against a real broker.

> [!TIP]
> If you want to learn more about Spring JMS, head over to the [Spring JMS tutorials page](../README.md).

## What is Apache Artemis?

[Apache Artemis](https://artemis.apache.org/) is an open source, multi-protocol message broker. It started from the code base of [HornetQ](https://en.wikipedia.org/wiki/HornetQ), was developed for years as ActiveMQ Artemis, the next generation broker of the Apache ActiveMQ project, and became an [Apache project of its own](https://artemis.apache.org/news/artemis-tlp) at the end of 2025. It fully supports Jakarta Messaging (JMS), next to protocols such as AMQP, MQTT and STOMP.

You still see the old name in a few places: the Java packages of Artemis start with `org.apache.activemq.artemis`, and Spring Boot calls its support `spring-boot-starter-artemis`, configured with `spring.artemis.*` properties. The Maven group of Artemis changed to `org.apache.artemis` with version 2.50.

For our Spring code, the broker makes no difference: the `JmsTemplate` and `@JmsListener` work with any JMS broker. Only the dependencies and the connection settings change.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)
* Apache Artemis 2.57 (managed by Spring Boot)

Our project has the following directory structure:

```text
spring-jms-artemis-hello-world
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

The project contains the [Maven wrapper](https://maven.apache.org/tools/wrapper/), so the only thing you need is a **JDK**. See the [ActiveMQ tutorial](../spring-jms-activemq-hello-world/README.md#maven-setup) for more on the Maven setup and the Java version.

The below link opens [Spring Initializr](https://start.spring.io/) with all the options of this example already filled in. The selected dependencies are **Spring for Apache ActiveMQ Artemis** and **Docker Compose Support**.

**[Open the pre-filled Spring Initializr form](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.1&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-jms-artemis-hello-world&name=spring-jms-artemis-hello-world&description=Spring%20JMS%20Artemis%20Example&packageName=com.codenotfound.jms&dependencies=artemis,docker-compose)**

Compared to the ActiveMQ tutorial, the dependencies are:

* `spring-boot-starter-artemis` instead of `spring-boot-starter-activemq`. It brings in Spring JMS, the Artemis JMS client (`artemis-jakarta-client`) and the Spring Boot auto-configuration for both.
* `spring-boot-starter-artemis-test`, the test-scoped starter with JUnit, AssertJ and Mockito.
* `artemis-jakarta-server` instead of `activemq-broker`. It is the Artemis server, in the `test` scope, so our test can start an **embedded Artemis server** inside the test JVM. Add it by hand, it is not part of the Initializr project.
* `spring-boot-docker-compose` and `testcontainers-junit-jupiter`, for running the application against Artemis in Docker, exactly as in the ActiveMQ tutorial.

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
  <artifactId>spring-jms-artemis-hello-world</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>spring-jms-artemis-hello-world</name>
  <description>Spring JMS Artemis Example</description>
  <url>https://github.com/code-not-found/spring-jms/tree/master/spring-jms-artemis-hello-world</url>

  <properties>
    <java.version>25</java.version>
  </properties>

  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-artemis</artifactId>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-docker-compose</artifactId>
      <scope>runtime</scope>
      <optional>true</optional>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-artemis-test</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.apache.artemis</groupId>
      <artifactId>artemis-jakarta-server</artifactId>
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
        being loaded dynamically (and the class data sharing warning it causes), and the native
        library and sun.misc.Unsafe use of the embedded Artemis server (options exist as of Java 24) -->
      <id>quiet-tests</id>
      <activation>
        <jdk>[24,)</jdk>
      </activation>
      <properties>
        <argLine>-Xshare:off -XX:+EnableDynamicAgentLoading --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow</argLine>
      </properties>
    </profile>
  </profiles>

</project>
```

The `quiet-tests` profile at the bottom is not needed for Spring JMS. On Java 24 and newer it passes JVM options to the tests that hide warnings which are not caused by our code. Compared to the ActiveMQ tutorial, it has two more options for the embedded Artemis server: `--enable-native-access=ALL-UNNAMED`, because Artemis loads a native library for its journal, and `--sun-misc-unsafe-memory-access=allow`, because a library Artemis uses (JCTools) calls `sun.misc.Unsafe`.

## Spring Boot Setup

The `SpringJmsApplication` class is the same as in the ActiveMQ tutorial:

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

Spring Boot **auto-configures Spring JMS for Artemis**. Because Spring JMS and the Artemis client are on the classpath, it creates these beans:

| Bean created by Spring Boot | Used by | Configured by |
| --- | --- | --- |
| Artemis `ActiveMQConnectionFactory` (from the `org.apache.activemq.artemis.jms.client` package), wrapped in a `CachingConnectionFactory` | the `JmsTemplate`, to open connections to the broker | `spring.artemis.*` (mode, broker URL, user, password) and `spring.jms.cache.*` |
| `EmbeddedActiveMQ`, an embedded Artemis server, only when `artemis-jakarta-server` is on the classpath | the connection factory, in embedded mode | `spring.artemis.embedded.*` |
| `JmsTemplate` | our `Sender`, to send messages | `spring.jms.template.*` |
| `DefaultJmsListenerContainerFactory` | every `@JmsListener` method, like the one in our `Receiver` | `spring.jms.listener.*` |

The `spring.artemis.mode` property decides where the connection factory connects to:

* `native` connects to a broker over the network, at `spring.artemis.broker-url`.
* `embedded` connects to the embedded Artemis server inside the application, through an in-VM connector instead of a network port.
* When you don't set the mode, Spring Boot chooses `embedded` when the Artemis server is on the classpath, and `native` when it isn't. In our project, that means `native` when the application runs, and `embedded` in the tests.

Create an `application.yml` file under `src/main/resources` with the connection settings of the broker. [Spring Boot picks up](https://docs.spring.io/spring-boot/reference/messaging/jms.html#messaging.jms.artemis) the properties under `spring.artemis`:

```yaml
spring:
  artemis:
    # the broker to connect to, unless Docker Compose starts one
    broker-url: tcp://localhost:61616
    # the user that the Artemis Docker image creates
    user: artemis
    password: artemis

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

* `spring.artemis.broker-url` is the address of the broker: `tcp://localhost:61616` is a broker on your own machine, on the default port of Artemis. When you run the application with Docker Compose (see [below](#run-the-application-against-artemis-in-docker)), Spring Boot ignores the connection settings of this file and connects to the broker in the container instead.
* Unlike ActiveMQ, Artemis requires a login by default. `user` and `password` are the credentials. `artemis` / `artemis` is the user that the [Artemis Docker image](https://hub.docker.com/r/apache/artemis) creates, see [Run ActiveMQ Locally](../docs/run-activemq-locally.md#apache-artemis).
* The `logging` levels hide the log messages of the libraries we use (`WARN`), and show the `INFO` messages of our own code.

> [!WARNING]
> These are the well-known demo credentials of the Docker image. Don't use them for a broker that others can reach.

## The Sender and the Receiver

The `Sender` and the `Receiver` are the same as in the ActiveMQ tutorial. Have a look at it for the explanation of the `JmsTemplate` and the `@JmsListener` annotation.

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

Artemis also creates the `helloworld.q` queue automatically, the first time it is used. Spring JMS sends to a queue by default, and Artemis creates an address with an anycast queue of the same name for it.

## Testing the Spring JMS Template & Listener

The `SpringJmsApplicationTest` sends a message with the `Sender`, and waits (for a maximum of 10 seconds) for the `CountDownLatch` of the `Receiver` to be lowered from 1 to 0.

The test sets `spring.artemis.mode` to `embedded`. Spring Boot then starts an embedded Artemis server (`artemis-jakarta-server` is on the test classpath) and connects to it, so no broker needs to be running. As the server is on the test classpath, Spring Boot would choose `embedded` anyway, but setting it makes clear which broker the test uses.

```java
package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// starts an embedded Artemis server inside the test JVM, so no broker needs to be running
@SpringBootTest(properties = "spring.artemis.mode=embedded")
class SpringJmsApplicationTest {

  @Autowired
  private Sender sender;

  @Autowired
  private Receiver receiver;

  @Test
  void testReceive() throws Exception {
    sender.send("Hello Spring JMS Artemis!");

    assertThat(receiver.getLatch().await(10, TimeUnit.SECONDS)).isTrue();
  }
}
```

Run the tests from the project root folder (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build. The `DockerComposeTest` runs first; without Docker it is skipped.

```text
[INFO] Running com.codenotfound.jms.DockerComposeTest
...
2026-12-15T17:03:46.242+01:00  INFO 26484 --- [           main] com.codenotfound.jms.Sender              : sending message='Hello Spring JMS Artemis in Docker!'
2026-12-15T17:03:46.301+01:00  INFO 26484 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received message='Hello Spring JMS Artemis in Docker!'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 7.393 s -- in com.codenotfound.jms.DockerComposeTest
[INFO] Running com.codenotfound.jms.SpringJmsApplicationTest

  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.2.1)

2026-12-15T17:03:47.851+01:00  INFO 26484 --- [           main] c.c.jms.SpringJmsApplicationTest         : Started SpringJmsApplicationTest in 0.513 seconds (process running for 10.994)
2026-12-15T17:03:47.857+01:00  INFO 26484 --- [           main] com.codenotfound.jms.Sender              : sending message='Hello Spring JMS Artemis!'
2026-12-15T17:03:47.867+01:00  INFO 26484 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received message='Hello Spring JMS Artemis!'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.546 s -- in com.codenotfound.jms.SpringJmsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Run the Application Against Artemis in Docker

The `compose.yaml` file in the project root describes an Artemis broker, in the version that matches the client Spring Boot manages:

```yaml
services:
  artemis:
    image: apache/artemis:2.57.0
    ports:
      - "61616"
      - "8161:8161"
```

* `"61616"` maps the broker port to a free port on your machine, so it doesn't clash with a broker that already runs on port 61616.
* `"8161:8161"` publishes the web console of Artemis on port 8161.

When the application starts, the [Docker Compose support](https://docs.spring.io/spring-boot/reference/features/dev-services.html#features.dev-services.docker-compose) of Spring Boot starts the container, recognizes the `artemis` service by its image name (`apache/artemis`), and creates the connection details from it: the `native` mode, the broker URL with the mapped port, and the user and password from the `ARTEMIS_USER` and `ARTEMIS_PASSWORD` environment variables of the container. They take precedence over the `spring.artemis.*` properties.

Start Docker, then start the application:

```bash
./mvnw spring-boot:run
```

The Artemis image comes with the `artemis` command line tool. Use it to send a message from a second command prompt:

```bash
docker compose exec artemis ./bin/artemis producer --destination queue://helloworld.q --message-count 1 --message "Hello from the Artemis CLI" --user artemis --password artemis
```

The `Receiver` of the running application logs the message:

```text
2026-12-15T17:04:04.922+01:00  INFO 48188 --- [           main] c.codenotfound.jms.SpringJmsApplication  : Started SpringJmsApplication in 6.625 seconds (process running for 6.929)
2026-12-15T17:04:08.110+01:00  INFO 48188 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received message='Hello from the Artemis CLI'
```

`artemis queue stat` shows that the queue has one consumer, our listener, and that the message was added and acknowledged:

```bash
docker compose exec artemis ./bin/artemis queue stat --user artemis --password artemis --queueName helloworld.q
```

```text
Connection brokerURL = tcp://localhost:61616
|NAME        |ADDRESS     |CONSUMER|MESSAGE|MESSAGES|DELIVERING|MESSAGES|SCHEDULED|ROUTING|INTERNAL|
|            |            | COUNT  | COUNT | ADDED  |  COUNT   | ACKED  |  COUNT  | TYPE  |        |
|helloworld.q|helloworld.q|   1    |   0   |   1    |    0     |   1    |    0    |ANYCAST| false  |
```

You can also look around in the web console: open [http://localhost:8161/console](http://localhost:8161/console) and log in with `artemis` / `artemis`.

Stop the application with `Ctrl+C`. The broker container stops too. `docker compose down` removes it.

> [!TIP]
> No Docker? Run `./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false` to turn the Docker Compose support off. The application then connects to the broker URL of the `application.yml`. [Run ActiveMQ Locally](../docs/run-activemq-locally.md) describes the ways to start a broker.

### Test the Docker Compose Setup

The `DockerComposeTest` turns the Docker Compose support on in a test, like in the ActiveMQ tutorial. It also turns the embedded server off: the container is our broker, so there's no need to start a second one. The test checks that the connection details come from the container (`native` mode, the mapped port), and then sends and receives a message. Testcontainers skips the test when Docker is not running.

```java
package com.codenotfound.jms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.artemis.autoconfigure.ArtemisConnectionDetails;
import org.springframework.boot.artemis.autoconfigure.ArtemisMode;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.junit.jupiter.Testcontainers;

// Spring Boot ignores compose.yaml in tests unless we ask for it, and the container is our broker,
// so we don't start the embedded one
@SpringBootTest(properties = {"spring.docker.compose.skip.in-tests=false",
    "spring.artemis.embedded.enabled=false"})
// skip the test instead of failing it when Docker isn't available
@Testcontainers(disabledWithoutDocker = true)
class DockerComposeTest {

  @Autowired
  private ArtemisConnectionDetails connectionDetails;

  @Autowired
  private Sender sender;

  @Autowired
  private Receiver receiver;

  @Test
  void testReceiveUsingBrokerOfComposeFile() throws Exception {
    // the broker in the container (tcp://127.0.0.1:<mapped port>), not the one of application.yml
    assertThat(connectionDetails.getMode()).isEqualTo(ArtemisMode.NATIVE);
    assertThat(connectionDetails.getBrokerUrl()).isNotEqualTo("tcp://localhost:61616");

    sender.send("Hello Spring JMS Artemis in Docker!");

    assertThat(receiver.getLatch().await(10, TimeUnit.SECONDS)).isTrue();
  }
}
```

The `logback-test.xml` file under `src/test/resources` is the same as in the ActiveMQ tutorial: it applies our log levels before Spring Boot configures the logging.

In this tutorial you learned how to connect Spring JMS to Apache Artemis, how to test with an embedded Artemis server, and how to run the application against Artemis in Docker.

Next, take a closer look at sending messages in the [Spring JMS JmsTemplate Example](../spring-jms-jmstemplate/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-jms/issues).
