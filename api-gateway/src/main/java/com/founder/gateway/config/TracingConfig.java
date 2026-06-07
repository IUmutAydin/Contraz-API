package com.founder.gateway.config;

import brave.Tracing;
import brave.handler.SpanHandler;
import brave.propagation.ThreadLocalCurrentTraceContext;
import brave.sampler.Sampler;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.brave.bridge.BraveBaggageManager;
import io.micrometer.tracing.brave.bridge.BraveCurrentTraceContext;
import io.micrometer.tracing.brave.bridge.BraveTracer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zipkin2.Span;
import zipkin2.reporter.AsyncReporter;
import zipkin2.reporter.Reporter;
import zipkin2.reporter.Sender;
import zipkin2.reporter.brave.ZipkinSpanHandler;
import zipkin2.reporter.urlconnection.URLConnectionSender;

@Configuration
public class TracingConfig {

    @Bean
    public Sender zipkinSender(@Value("${management.zipkin.tracing.endpoint}") String endpoint) {
        return URLConnectionSender.create(endpoint);
    }

    @Bean
    public Reporter<Span> spanReporter(Sender sender) {
        return AsyncReporter.create(sender);
    }

    @Bean
    public SpanHandler zipkinSpanHandler(Reporter<Span> reporter) {
        return ZipkinSpanHandler.create(reporter);
    }

    @Bean
    public Tracing braveTracing(SpanHandler spanHandler,
                                 @Value("${spring.application.name}") String serviceName,
                                 @Value("${management.tracing.sampling.probability:1.0}") float probability) {
        return Tracing.newBuilder()
                .localServiceName(serviceName)
                .addSpanHandler(spanHandler)
                .currentTraceContext(ThreadLocalCurrentTraceContext.create())
                .traceId128Bit(true)
                .sampler(Sampler.create(probability))
                .build();
    }

    @Bean
    public Tracer micrometerTracer(Tracing tracing) {
        return new BraveTracer(
                tracing.tracer(),
                new BraveCurrentTraceContext(tracing.currentTraceContext()),
                new BraveBaggageManager()
        );
    }

    @Bean
    public ObservationRegistry observationRegistry() {
        return ObservationRegistry.create();
    }
}
