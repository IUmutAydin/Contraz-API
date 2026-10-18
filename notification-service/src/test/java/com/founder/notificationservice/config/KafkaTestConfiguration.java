package com.founder.notificationservice.config;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;

import java.util.LinkedHashMap;
import java.util.Map;

@TestConfiguration
@EnableKafka
public class KafkaTestConfiguration {

    @Bean
    @Primary
    public KafkaTemplate<String, Object> kafkaTemplate() {
        var producerFactory = new DefaultKafkaProducerFactory<String, Object>(
                Map.<String, Object>of(
                        ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KafkaTestContainer.getBootstrapServers(),
                        ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                        ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
        producerFactory.setValueSerializerSupplier(() -> {
            Map<Class<?>, Serializer<?>> delegates = new LinkedHashMap<>();
            delegates.put(byte[].class, new ByteArraySerializer());
            var defaultSerializer = new StringSerializer();
            defaultSerializer.configure(producerFactory.getConfigurationProperties(), false);
            delegates.put(Object.class, defaultSerializer);
            return new DelegatingByTypeSerializer(delegates, true);
        });
        return new KafkaTemplate<>(producerFactory);
    }
}
