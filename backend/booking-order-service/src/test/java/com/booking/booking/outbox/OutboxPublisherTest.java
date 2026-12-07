package com.booking.booking.outbox;

import com.booking.booking.domain.OutboxEvent;
import com.booking.booking.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Phase 7.4: kiểm tra publisher outbox gửi event và đánh dấu published, dừng batch khi lỗi.
 */
class OutboxPublisherTest {

    private final OutboxEventRepository repository = mock(OutboxEventRepository.class);

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);

    private final OutboxPublisher publisher = new OutboxPublisher(repository, kafkaTemplate);

    @Test
    void publishesPendingEventsAndMarksThemPublished() {
        OutboxEvent first = new OutboxEvent("BOOKING", "b-1", "booking.created", "{\"id\":\"b-1\"}");
        OutboxEvent second = new OutboxEvent("ORDER", "o-1", "order.confirmed", "{\"id\":\"o-1\"}");
        when(repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc())
                .thenReturn(List.of(first, second));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        publisher.publishPending();

        verify(kafkaTemplate).send("booking.created", "b-1", "{\"id\":\"b-1\"}");
        verify(kafkaTemplate).send("order.confirmed", "o-1", "{\"id\":\"o-1\"}");
        verify(repository, times(2)).save(any(OutboxEvent.class));
        assertThat(first.getPublishedAt()).isNotNull();
        assertThat(second.getPublishedAt()).isNotNull();
    }

    @Test
    void stopsBatchWhenKafkaSendFailsAndLeavesEventsUnpublished() {
        OutboxEvent first = new OutboxEvent("BOOKING", "b-1", "booking.created", "{}");
        OutboxEvent second = new OutboxEvent("BOOKING", "b-2", "booking.created", "{}");
        when(repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc())
                .thenReturn(List.of(first, second));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("Kafka down"));

        publisher.publishPending();

        verify(repository, never()).save(any(OutboxEvent.class));
        assertThat(first.getPublishedAt()).isNull();
        assertThat(second.getPublishedAt()).isNull();
    }

    @Test
    void doesNothingWhenOutboxIsEmpty() {
        when(repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).thenReturn(List.of());

        publisher.publishPending();

        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
        verify(repository, never()).save(any(OutboxEvent.class));
    }
}
