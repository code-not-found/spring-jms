package com.codenotfound.jms;

import jakarta.jms.ConnectionFactory;
import org.springframework.boot.jms.ConnectionFactoryUnwrapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.handler.LoggingHandler;
import org.springframework.integration.jms.dsl.Jms;
import org.springframework.jms.core.JmsTemplate;

@Configuration
public class IntegrationConfig {

  public static final String ORDER_QUEUE = "order.q";
  public static final String SHIPPING_QUEUE = "shipping.q";
  public static final String INVALID_ORDER_QUEUE = "invalid-order.q";

  private static final String LOG_CATEGORY = "com.codenotfound.jms.OrderFlow";

  @Bean
  IntegrationFlow orderFlow(ConnectionFactory connectionFactory, JmsTemplate jmsTemplate) {
    return IntegrationFlow
        // receive the orders from the order queue
        .from(Jms.messageDrivenChannelAdapter(
            ConnectionFactoryUnwrapper.unwrapCaching(connectionFactory)).destination(ORDER_QUEUE))
        .log(LoggingHandler.Level.INFO, LOG_CATEGORY, message -> "received " + message.getPayload())
        // let only valid orders pass, send the others to the invalid order queue
        .filter(String.class, order -> order.startsWith("order-"),
            filter -> filter.discardFlow(invalid -> invalid
                .log(LoggingHandler.Level.WARN, LOG_CATEGORY,
                    message -> "discarded " + message.getPayload())
                .handle(Jms.outboundAdapter(jmsTemplate).destination(INVALID_ORDER_QUEUE))))
        // turn the order into a shipment
        .transform(String.class, order -> "shipment for " + order)
        .log(LoggingHandler.Level.INFO, LOG_CATEGORY, message -> "sending " + message.getPayload())
        // send the shipment to the shipping queue
        .handle(Jms.outboundAdapter(jmsTemplate).destination(SHIPPING_QUEUE))
        .get();
  }
}
