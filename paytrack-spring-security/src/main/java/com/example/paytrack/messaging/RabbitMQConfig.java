package com.example.paytrack.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(
        name = "paytrack.messaging.enabled",
        havingValue = "true"
)
public class RabbitMQConfig {

    public static final String MAIN_QUEUE =
            "paytrack.events.queue";

    public static final String DEAD_LETTER_QUEUE =
            "paytrack.events.dlq";

    public static final String MAIN_EXCHANGE =
            "paytrack.events.exchange";

    public static final String DEAD_LETTER_EXCHANGE =
            "paytrack.events.dlx";

    public static final String MAIN_ROUTING_KEY =
            "paytrack.events";

    public static final String DEAD_LETTER_ROUTING_KEY =
            "paytrack.events.failed";

    @Bean
    public Declarables paytrackMessagingTopology() {

        DirectExchange mainExchange =
                new DirectExchange(MAIN_EXCHANGE, true, false);

        DirectExchange deadLetterExchange =
                new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);

        Queue mainQueue = QueueBuilder
                .durable(MAIN_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_LETTER_ROUTING_KEY)
                .build();

        Queue deadLetterQueue = QueueBuilder
                .durable(DEAD_LETTER_QUEUE)
                .build();

        Binding mainBinding = BindingBuilder
                .bind(mainQueue)
                .to(mainExchange)
                .with(MAIN_ROUTING_KEY);

        Binding deadLetterBinding = BindingBuilder
                .bind(deadLetterQueue)
                .to(deadLetterExchange)
                .with(DEAD_LETTER_ROUTING_KEY);

        return new Declarables(
                mainExchange,
                deadLetterExchange,
                mainQueue,
                deadLetterQueue,
                mainBinding,
                deadLetterBinding
        );
    }
}