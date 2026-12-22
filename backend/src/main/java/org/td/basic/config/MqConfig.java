package org.td.basic.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MqConfig {

    public static final String INQUIRY_SEND_QUEUE = "linkshu.inquiry.send";

    @Bean
    public Queue inquirySendQueue() {
        return QueueBuilder.durable(INQUIRY_SEND_QUEUE).build();
    }

    /**
     * 统一用 JSON 消息：避免 JDK 序列化被反序列化白名单拦截。
     */
    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
