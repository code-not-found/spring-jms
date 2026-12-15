package com.codenotfound.jms;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.support.converter.JacksonJsonMessageConverter;
import org.springframework.jms.support.converter.MessageType;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class JmsConfig {

  public static final String TYPE_ID_PROPERTY = "_type";

  @Bean
  JacksonJsonMessageConverter jacksonJsonMessageConverter(JsonMapper jsonMapper) {
    JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(jsonMapper);
    // send the JSON as a TextMessage instead of a BytesMessage
    converter.setTargetType(MessageType.TEXT);
    // the JMS property that tells the receiver which type the JSON is
    converter.setTypeIdPropertyName(TYPE_ID_PROPERTY);
    // a short type id instead of the Java class name
    converter.setTypeIdMappings(Map.of("order", Order.class));
    // trust no packages, so only the type ids above are accepted
    converter.setTrustedPackages();
    return converter;
  }
}
