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
