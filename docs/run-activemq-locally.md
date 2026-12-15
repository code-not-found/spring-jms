# Run ActiveMQ Locally

The tests of the tutorials use an embedded broker, so you don't need a broker to build them. To watch messages arrive, or to run an example as an application, you need a real one. This page shows how to start [Apache ActiveMQ](https://activemq.apache.org/components/classic/) (ActiveMQ "Classic") or [Apache Artemis](https://artemis.apache.org/) on your machine with Docker.

## What You Need

* [Docker](https://docs.docker.com/get-docker/), for example Docker Desktop.

> [!TIP]
> The [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md) and the [Spring JMS Artemis Example](../spring-jms-artemis-hello-world/README.md) contain their own `compose.yaml` file: `./mvnw spring-boot:run` starts the broker for you with the Docker Compose support of Spring Boot. Use this page for the other tutorials, or to keep a broker running between runs.

## The Compose File

The [`compose.yaml`](compose.yaml) file next to this page describes both brokers, in the versions that match the clients Spring Boot 4.2 manages:

```yaml
# Start ONE of the brokers, both listen on port 61616:
#   docker compose -f docs/compose.yaml up -d activemq
#   docker compose -f docs/compose.yaml up -d artemis
services:
  activemq:
    image: apache/activemq:6.3.3
    ports:
      - "61616:61616"

  artemis:
    image: apache/artemis:2.57.0
    ports:
      - "61616:61616"
      - "8161:8161"
```

Both brokers listen on port 61616, the port the tutorials connect to, so start one of them at a time. All commands below run in the root folder of the repository.

## Apache ActiveMQ

Start the broker in the background:

```bash
docker compose -f docs/compose.yaml up -d activemq
```

The broker accepts connections on `tcp://localhost:61616` without a login. That is the `spring.activemq.broker-url` the tutorials use, so you only need to run them.

The ActiveMQ image contains the `activemq` command line tool. Let's use it to send a message to the `helloworld.q` queue, the queue of the [Spring JMS ActiveMQ Example](../spring-jms-activemq-hello-world/README.md). The tool splits the `--message` text on spaces, so send a single word:

```bash
docker compose -f docs/compose.yaml exec activemq activemq producer --destination queue://helloworld.q --messageCount 1 --message Hello
```

The message waits on the queue until a consumer takes it. `activemq browse` shows the messages on a queue without consuming them:

```bash
docker compose -f docs/compose.yaml exec activemq activemq browse --amqurl tcp://localhost:61616 helloworld.q
```

```text
JMS_HEADER_FIELD:JMSDestination = helloworld.q
JMS_HEADER_FIELD:JMSPriority = 4
JMS_HEADER_FIELD:JMSMessageID = ID:8279c20cbad3-38003-1797350105162-1:1:1:1:1
JMS_HEADER_FIELD:JMSTimestamp = 1797350105394
JMS_CUSTOM_FIELD:JMSXDeliveryCount = 1
JMS_HEADER_FIELD:JMSExpiration = 0
JMS_BODY_FIELD:JMSText = Hello
JMS_HEADER_FIELD:JMSDeliveryMode = persistent
JMS_HEADER_FIELD:JMSRedelivered = false
```

Now start the ActiveMQ example with its own Docker Compose support turned off, so it connects to this broker:

```bash
cd spring-jms-activemq-hello-world
./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.docker.compose.enabled=false
```

Its listener receives the message that was waiting:

```text
2026-12-15T16:56:57.978+01:00  INFO 17208 --- [           main] c.codenotfound.jms.SpringJmsApplication  : Started SpringJmsApplication in 0.922 seconds (process running for 1.213)
2026-12-15T16:56:57.996+01:00  INFO 17208 --- [ntContainer#0-1] com.codenotfound.jms.Receiver            : received message='Hello'
```

> [!NOTE]
> ActiveMQ has a web console on port 8161, but recent versions only accept requests to it from the machine the broker runs on. In a container, a request from your browser comes from outside the container, so the console answers with "403 Forbidden". That is why the compose file doesn't publish port 8161 for ActiveMQ, and why this page uses the command line tool instead.

Stop and remove the broker when you are done:

```bash
docker compose -f docs/compose.yaml down
```

## Apache Artemis

Start the broker in the background:

```bash
docker compose -f docs/compose.yaml up -d artemis
```

Artemis requires a login. The image creates the user `artemis` with the password `artemis`. Set them, together with the broker URL, as the `spring.artemis.*` properties of your application. The [Spring JMS Artemis Example](../spring-jms-artemis-hello-world/README.md) shows how.

The Artemis image contains the `artemis` command line tool. To send a message to the `helloworld.q` queue:

```bash
docker compose -f docs/compose.yaml exec artemis ./bin/artemis producer --destination queue://helloworld.q --message-count 1 --message "Hello from the Artemis CLI" --user artemis --password artemis
```

`artemis queue stat` shows the number of consumers and messages of a queue:

```bash
docker compose -f docs/compose.yaml exec artemis ./bin/artemis queue stat --user artemis --password artemis --queueName helloworld.q
```

```text
Connection brokerURL = tcp://localhost:61616
|NAME        |ADDRESS     |CONSUMER|MESSAGE|MESSAGES|DELIVERING|MESSAGES|SCHEDULED|ROUTING|INTERNAL|
|            |            | COUNT  | COUNT | ADDED  |  COUNT   | ACKED  |  COUNT  | TYPE  |        |
|helloworld.q|helloworld.q|   0    |   1   |   1    |    0     |   0    |    0    |ANYCAST| false  |
```

The message waits on the queue (`MESSAGE COUNT` 1) until a consumer takes it, for example the [Spring JMS Artemis Example](../spring-jms-artemis-hello-world/README.md) started with `--spring.docker.compose.enabled=false`.

Artemis also has a web console: open [http://localhost:8161/console](http://localhost:8161/console) and log in with `artemis` / `artemis`. It shows the addresses and queues of the broker, and you can browse and send messages from it.

Stop and remove the broker when you are done:

```bash
docker compose -f docs/compose.yaml down
```

## Without Docker

You can also download a broker and run it directly on your machine. It needs a Java runtime. Follow the getting started guide of [ActiveMQ](https://activemq.apache.org/components/classic/documentation/getting-started) or [Artemis](https://artemis.apache.org/components/artemis/documentation/latest/using-server.html).
