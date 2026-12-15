# Spring JMS Tutorials

[![Build](https://github.com/code-not-found/spring-jms/actions/workflows/build.yml/badge.svg)](https://github.com/code-not-found/spring-jms/actions/workflows/build.yml)
[![CodeQL](https://github.com/code-not-found/spring-jms/actions/workflows/codeql.yml/badge.svg)](https://github.com/code-not-found/spring-jms/actions/workflows/codeql.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_spring-jms&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=code-not-found_spring-jms)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_spring-jms&metric=coverage)](https://sonarcloud.io/summary/new_code?id=code-not-found_spring-jms)
[![MIT licensed](https://img.shields.io/badge/license-MIT-blue.svg)](./LICENSE)

Hands-on tutorials that get you up and running with [Spring JMS](https://docs.spring.io/spring-framework/reference/integration/jms.html) and [Spring Boot](https://spring.io/projects/spring-boot), using [Apache ActiveMQ](https://activemq.apache.org/) and [Apache Artemis](https://artemis.apache.org/) as the message broker.

Every tutorial is a **self-contained Maven project** with detailed explanations, working source code and a test that proves it works. The explanation lives in the `README.md` of each folder, right next to the code it describes. Everything is built and tested on every change with **Spring Boot 4.2** and **Java 25**.

## What is Spring JMS?

The [Jakarta Messaging](https://jakarta.ee/specifications/messaging/) API (JMS) is the standard Java API to send messages to and receive messages from a message broker. Spring JMS, part of the Spring Framework, makes that API a lot easier to use.

It provides a `JmsTemplate` (and, since Spring Framework 7, the fluent `JmsClient`) as a high-level abstraction for sending messages. It also contains support for message-driven POJOs with `@JmsListener` annotations and a listener container. With Spring Boot, all of this is auto-configured from a few properties.

## Tutorials

The tutorials are ordered as a learning path. If you are new to Spring JMS, start at the top.

_Would you like to see another tutorial? [Open an issue](https://github.com/code-not-found/spring-jms/issues)._

### Basics

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring JMS ActiveMQ Example](spring-jms-activemq-hello-world/README.md) | Send and receive a message with `JmsTemplate` and `@JmsListener` on Apache ActiveMQ, using Spring Boot auto-configuration | Up to date |
| [Spring JMS Artemis Example](spring-jms-artemis-hello-world/README.md) | The same with Apache Artemis, the next generation broker | Up to date |

### Sending and receiving

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring JMS JmsTemplate Example](spring-jms-jmstemplate/README.md) | Send and synchronously receive with `JmsTemplate` and the new `JmsClient`: a request and reply matched with a correlation ID, a message selector and a receive timeout | Up to date |
| [Spring JMS Listener Example](spring-jms-listener/README.md) | The listener containers behind `@JmsListener`: the default and the simple container, their configuration, and a `MessageListener` registered in code | Up to date |
| [Spring JMS Annotations Example](spring-jms-annotations/README.md) | What a `@JmsListener` method can do: headers, replies with `@SendTo`, concurrency, and starting and stopping a listener | Up to date |

### Messages

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring JMS Message Converter Example](spring-jms-message-converter/README.md) | Send and receive Java objects as JSON with the `JacksonJsonMessageConverter`, and control which types a message can turn into | Up to date |
| [Spring JMS Message Selector Example](spring-jms-message-selector/README.md) | Split the messages of one queue over several listeners with message selectors on JMS properties, and what happens to a message no selector matches | Up to date |

### Publish/subscribe

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring JMS Topic Example](spring-jms-topic/README.md) | Publish a message to a topic so that every subscriber gets a copy, and keep messages for an absent subscriber with a durable subscription | Up to date |

### Spring Integration

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Spring JMS Integration Example](spring-jms-integration/README.md) | A Spring Integration flow in the Java DSL that receives from a queue with a JMS channel adapter, filters and transforms the messages, and sends them on | Up to date |
| [Spring JMS Integration Gateway Example](spring-jms-integration-gateway/README.md) | Request and reply over JMS behind a plain Java interface, with a messaging gateway and the JMS outbound and inbound gateways of Spring Integration | Up to date |

## Requirements

* A JDK. The tutorials use **Java 25**, a free open source build is available from [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=25). Spring Boot 4 runs on Java 17 and higher, so an older JDK works if you change the `java.version` property in the `pom.xml`.
* Nothing else: every project contains the [Maven wrapper](https://maven.apache.org/tools/wrapper/), so you build it with `./mvnw verify` (`mvnw verify` on Windows). Run `./mvnw verify` in the repository root to build all tutorials at once.
* The tests use an embedded broker, so you do not need to install ActiveMQ or Docker to run them. To run an example against a real broker, see [Run ActiveMQ Locally](docs/run-activemq-locally.md).

## Looking for the old versions?

These tutorials used to target Spring Boot 2.1 and Java 11. That code is still available under the [`legacy` tag](https://github.com/code-not-found/spring-jms/tree/legacy).

## References

* [Spring Framework - JMS (Java Message Service)](https://docs.spring.io/spring-framework/reference/integration/jms.html)
* [Spring Boot - JMS](https://docs.spring.io/spring-boot/reference/messaging/jms.html)
* [Apache ActiveMQ - Documentation](https://activemq.apache.org/components/classic/documentation/)
* [GitHub - spring-projects/spring-framework/spring-jms](https://github.com/spring-projects/spring-framework/tree/main/spring-jms)
* [Stack Overflow - Spring-JMS Questions](https://stackoverflow.com/questions/tagged/spring-jms)
