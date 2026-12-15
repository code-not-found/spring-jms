package com.codenotfound.jms;

import jakarta.jms.ConnectionFactory;
import org.springframework.boot.jms.ConnectionFactoryUnwrapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.handler.LoggingHandler;
import org.springframework.integration.jms.dsl.Jms;

@Configuration
public class IntegrationConfig {

  public static final String ORDER_QUEUE = "order.q";

  private static final String LOG_CATEGORY = "com.codenotfound.jms.OrderFlow";

  // the client side: from the OrderGateway to the order queue, and the reply back
  @Bean
  IntegrationFlow orderClientFlow(ConnectionFactory connectionFactory) {
    return IntegrationFlow.from(OrderGateway.class)
        .log(LoggingHandler.Level.INFO, LOG_CATEGORY,
            message -> "sending request " + message.getPayload())
        .handle(Jms.outboundGateway(connectionFactory).requestDestination(ORDER_QUEUE))
        .log(LoggingHandler.Level.INFO, LOG_CATEGORY,
            message -> "received reply " + message.getPayload())
        .get();
  }

  // the service side: from the order queue to the OrderService, and its result back as reply
  @Bean
  IntegrationFlow orderServiceFlow(ConnectionFactory connectionFactory, OrderService orderService) {
    return IntegrationFlow
        .from(Jms.inboundGateway(ConnectionFactoryUnwrapper.unwrapCaching(connectionFactory))
            .requestDestination(ORDER_QUEUE))
        .handle(String.class, (order, headers) -> orderService.process(order))
        .get();
  }
}
