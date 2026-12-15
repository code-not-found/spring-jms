package com.codenotfound.jms;

// Spring Integration implements this interface: see IntegrationFlow.from(OrderGateway.class)
public interface OrderGateway {

  // sends the order and waits for the status
  String placeOrder(String order);
}
