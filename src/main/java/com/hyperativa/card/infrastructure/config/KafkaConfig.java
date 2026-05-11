package com.hyperativa.card.infrastructure.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * KafkaConfig — configures retry strategy and dead-letter queue.
 *
 * Retry strategy — ExponentialBackOff:
 * - Attempt 1: immediate
 * - Attempt 2: after 2 seconds
 * - Attempt 3: after 4 seconds
 * - Attempt 4: after 8 seconds
 * - After 4 failures → publishes to Dead Letter Topic (DLT)
 *
 * Why ExponentialBackOff instead of FixedBackOff?
 * - Avoids thundering herd — all consumers retrying at the same time
 * - Gives time for transient failures to recover (DB timeout, network blip)
 * - Standard pattern in production distributed systems
 *
 * Dead Letter Topic: card-batch-processing.DLT
 * - Failed messages are never lost
 * - Can be inspected, fixed and reprocessed manually
 * - Standard pattern for production observability
 */
@Slf4j
@Configuration
public class KafkaConfig {

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String>
    kafkaListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory,
            KafkaTemplate<String, String> kafkaTemplate) {

        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();

        factory.setConsumerFactory(consumerFactory);

        ExponentialBackOff backOff = new ExponentialBackOff();
        backOff.setInitialInterval(2000L);  // 2 seconds initial wait
        backOff.setMultiplier(2.0);         // doubles each attempt: 2s, 4s, 8s
        backOff.setMaxAttempts(4);          // max 4 attempts before DLT
        backOff.setMaxInterval(10000L);     // cap at 10 seconds

        DeadLetterPublishingRecoverer recoverer =
                new DeadLetterPublishingRecoverer(kafkaTemplate);

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);

        errorHandler.setRetryListeners((record, ex, deliveryAttempt) ->
                log.warn("Kafka retry attempt {} for topic: {}, offset: {}, error: {}",
                        deliveryAttempt,
                        record.topic(),
                        record.offset(),
                        ex.getMessage())
        );

        factory.setCommonErrorHandler(errorHandler);

        return factory;
    }
}
