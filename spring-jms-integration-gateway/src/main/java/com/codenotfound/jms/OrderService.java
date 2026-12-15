package com.codenotfound.jms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class OrderService {

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderService.class);

  public String process(String order) {
    String status = order.startsWith("order-") ? "Accepted" : "Rejected";
    LOGGER.info("processed order='{}' with status='{}'", order, status);
    return status;
  }
}
