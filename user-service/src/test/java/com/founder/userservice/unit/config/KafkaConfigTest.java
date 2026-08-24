package com.founder.userservice.unit.config;

import com.founder.userservice.config.KafkaConfig;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DefaultErrorHandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class KafkaConfigTest {

    @Test
    void kafkaErrorHandler_createsDefaultErrorHandler() {
        KafkaOperations<Object, Object> kafkaOperations = mock();

        var errorHandler = new KafkaConfig().kafkaErrorHandler(kafkaOperations);

        assertThat(errorHandler).isInstanceOf(DefaultErrorHandler.class);
    }
}
