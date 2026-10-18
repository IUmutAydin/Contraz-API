package com.founder.notificationservice.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.kafka.autoconfigure.DefaultKafkaProducerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    @Bean
    @ConditionalOnBean(KafkaOperations.class)
    public CommonErrorHandler kafkaErrorHandler(KafkaOperations<?, ?> kafkaOperations) {
        var recoverer = new DeadLetterPublishingRecoverer(kafkaOperations, (record, exception) -> {
            if (record.topic().endsWith(".DLT")) {
                return null;
            }
            return new TopicPartition(record.topic() + ".DLT", record.partition());
        });
        recoverer.setFailIfSendResultIsError(true);
        var errorHandler = new DefaultErrorHandler(recoverer, new FixedBackOff(2000L, 3L));
        errorHandler.addNotRetryableExceptions(DeserializationException.class, SerializationException.class);
        return errorHandler;
    }

    @Bean
    public DefaultKafkaProducerFactoryCustomizer kafkaProducerFactoryCustomizer() {
        return this::configureValueSerializer;
    }

    @SuppressWarnings("unchecked")
    private void configureValueSerializer(DefaultKafkaProducerFactory<?, ?> producerFactory) {
        var typedProducerFactory = (DefaultKafkaProducerFactory<Object, Object>) producerFactory;
        typedProducerFactory.setValueSerializerSupplier(() -> {
            Map<Class<?>, Serializer<?>> delegates = new LinkedHashMap<>();
            delegates.put(byte[].class, new ByteArraySerializer());
            var defaultSerializer = new JsonSerializer<>();
            defaultSerializer.configure(producerFactory.getConfigurationProperties(), false);
            delegates.put(Object.class, defaultSerializer);
            return new DelegatingByTypeSerializer(delegates, true);
        });
    }
}
