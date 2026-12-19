package com.example.paytrack.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@ConditionalOnProperty(
        name = "paytrack.messaging.enabled",
        havingValue = "true"
)
public class PaytrackMessageProducer {

    private static final Logger log =
            LoggerFactory.getLogger(PaytrackMessageProducer.class);

    private final RabbitTemplate rabbitTemplate;

    public PaytrackMessageProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public String publish(String payload) {

        String messageId = UUID.randomUUID().toString();

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.MAIN_EXCHANGE,
                RabbitMQConfig.MAIN_ROUTING_KEY,
                payload,
                message -> {
                    message.getMessageProperties()
                            .setMessageId(messageId);

                    message.getMessageProperties()
                            .setDeliveryMode(
                                    MessageDeliveryMode.PERSISTENT
                            );

                    return message;
                }
        );

        log.info("Message publish requested: id={}", messageId);

        return messageId;
    }
}