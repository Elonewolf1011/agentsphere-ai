package com.agentsphere.ai.matching;

import io.micrometer.core.instrument.MeterRegistry;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RoutingMetricsService {

    private final MeterRegistry meterRegistry;

    public void recordStage(
            String stage,
            long durationNanos) {

        meterRegistry.timer(
                "agentsphere.routing.stage",
                "stage",
                stage
        ).record(
                durationNanos,
                TimeUnit.NANOSECONDS
        );
    }

    public void recordCandidates(
            String stage,
            int count) {

        meterRegistry.summary(
                "agentsphere.routing.candidates",
                "stage",
                stage
        ).record(count);
    }

    public void recordOutcome(String outcome) {

        meterRegistry.counter(
                "agentsphere.routing.events",
                "outcome",
                outcome
        ).increment();
    }

    public void recordTotal(long durationNanos) {

        meterRegistry.timer(
                "agentsphere.routing.duration"
        ).record(
                durationNanos,
                TimeUnit.NANOSECONDS
        );
    }
}