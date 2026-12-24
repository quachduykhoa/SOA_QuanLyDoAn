package com.soa.notification.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String EXCHANGE = "qnu.nckh.exchange";
    public static final String NOTIFICATION_QUEUE = "qnu.notification.queue";
    public static final String NOTIFICATION_ROUTING_KEY = "qnu.notification";
    public static final String DLX = "qnu.nckh.dlx";
    public static final String DLQ = "qnu.notification.dlq";

    @Bean
    public Declarables notificationTopology() {
        TopicExchange exchange = new TopicExchange(EXCHANGE);
        DirectExchange dlx = new DirectExchange(DLX);
        Queue queue = QueueBuilder.durable(NOTIFICATION_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", DLQ)
                .build();
        Queue dlq = QueueBuilder.durable(DLQ).build();
        return new Declarables(
                exchange, dlx, queue, dlq,
                BindingBuilder.bind(queue).to(exchange).with(NOTIFICATION_ROUTING_KEY),
                BindingBuilder.bind(dlq).to(dlx).with(DLQ));
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
