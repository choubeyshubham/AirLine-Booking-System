package in.choubeyshubham.payment_service.event;


import in.choubeyshubham.event.PaymentCompletedEvent;
import in.choubeyshubham.event.PaymentFailedEvent;
import in.choubeyshubham.payment_service.model.Payment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void sendPaymentCompleted(Payment payment) {
        PaymentCompletedEvent event = PaymentCompletedEvent.builder()
                .paymentId(payment.getId())
                .bookingId(payment.getBookingId())
                .userId(payment.getUserId())
                .amount(payment.getAmount())
                .transactionId(payment.getTransactionId())
                .providerPaymentId(payment.getProviderPaymentId())
                .paymentGateway(payment.getProvider() != null ? payment.getProvider().name() : null)
                .paidAt(payment.getPaidAt())
                .build();

        String key = String.valueOf(payment.getBookingId());
        kafkaTemplate.send("payment.completed", key, event).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish PaymentCompletedEvent for payment ID: {}, booking ID: {}",
                        payment.getId(), payment.getBookingId(), ex);
            } else {
                log.info("Published PaymentCompletedEvent for payment ID: {}, booking ID: {}",
                        payment.getId(), payment.getBookingId());
            }
        });
    }

    public void sendPaymentFailed(Payment payment) {
        PaymentFailedEvent event = PaymentFailedEvent.builder()
                .paymentId(payment.getId())
                .bookingId(payment.getBookingId())
                .userId(payment.getUserId())
                .amount(payment.getAmount())
                .transactionId(payment.getTransactionId())
                .failureReason(payment.getFailureReason())
                .failedAt(LocalDateTime.now())
                .build();

        String key = String.valueOf(payment.getBookingId());
        kafkaTemplate.send("payment.failed", key, event).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish PaymentFailedEvent for payment ID: {}, booking ID: {}",
                        payment.getId(), payment.getBookingId(), ex);
            } else {
                log.warn("Published PaymentFailedEvent for payment ID: {} - Reason: {}",
                        payment.getId(), payment.getFailureReason());
            }
        });
    }
}
