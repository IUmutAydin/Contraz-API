package com.founder.notificationservice.unit.config;

import com.founder.notificationservice.config.KafkaConfig;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.support.SendResult;
import org.springframework.util.backoff.FixedBackOff;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KafkaConfigTest {

    @Test
    void kafkaErrorHandler_isRegisteredAndAppliedToListenerFactory() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(KafkaAutoConfiguration.class))
                .withUserConfiguration(KafkaConfig.class)
                .withPropertyValues("spring.kafka.admin.auto-create=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(CommonErrorHandler.class);
                    var errorHandler = context.getBean(CommonErrorHandler.class);
                    var factory = context.getBean("kafkaListenerContainerFactory",
                            ConcurrentKafkaListenerContainerFactory.class);
                    var container = factory.createContainer("kafka-config-test.events");
                    assertThat(errorHandler).isInstanceOf(DefaultErrorHandler.class);
                    assertThat(container.getCommonErrorHandler()).isSameAs(errorHandler);
                });
    }

    @Test
    @SuppressWarnings("unchecked")
    void kafkaErrorHandler_publishesRecordToDeadLetterTopicAfterThreeRetries() {
        KafkaOperations<Object, Object> kafkaOperations = mock();
        when(kafkaOperations.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        var errorHandler = (DefaultErrorHandler) new KafkaConfig().kafkaErrorHandler(kafkaOperations);
        errorHandler.setBackOffFunction((record, exception) -> new FixedBackOff(0L, 3L));
        var record = new ConsumerRecord<>("club.events", 2, 11L, "key", "payload");
        Consumer<Object, Object> consumer = mock();
        MessageListenerContainer container = mock();
        var exception = new IllegalStateException("test failure");

        assertThat(errorHandler.handleOne(exception, record, consumer, container)).isFalse();
        assertThat(errorHandler.handleOne(exception, record, consumer, container)).isFalse();
        assertThat(errorHandler.handleOne(exception, record, consumer, container)).isFalse();
        assertThat(errorHandler.handleOne(exception, record, consumer, container)).isTrue();

        verify(kafkaOperations, times(1)).send(argThat((ProducerRecord<Object, Object> publishedRecord) ->
                publishedRecord.topic().equals("club.events.DLT")));
    }
}
