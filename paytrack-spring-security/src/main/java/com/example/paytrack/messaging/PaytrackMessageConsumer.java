package com.example.paytrack.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
@ConditionalOnProperty(
        name = "paytrack.messaging.enabled",
        havingValue = "true"
)
public class PaytrackMessageConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(PaytrackMessageConsumer.class);

    @RabbitListener(queues = RabbitMQConfig.MAIN_QUEUE)
    public void consume(Message message) throws InterruptedException {

        String payload = new String(
                message.getBody(),
                StandardCharsets.UTF_8
        );

        boolean redelivered = Boolean.TRUE.equals(
                message.getMessageProperties().getRedelivered()
        );

        String messageId =
                message.getMessageProperties().getMessageId();

        log.info(
                "Processing message: id={}, redelivered={}",
                messageId,
                redelivered
        );

        switch (payload) {

            case "TEST_FAILURE":
                log.warn("Simulating message processing failure");

                throw new IllegalStateException(
                        "Intentional test failure"
                );

            case "TEST_SLOW":
                log.info("Starting slow message processing");

                Thread.sleep(30000);

                log.info("Slow message processing completed");
                break;

            case "TEST_SUCCESS":
                log.info("Test message processed successfully");
                break;

            default:
                throw new IllegalArgumentException(
                        "Unsupported message type"
                );
        }

        log.info(
                "Message processing completed: id={}",
                messageId
        );
    }
}