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
