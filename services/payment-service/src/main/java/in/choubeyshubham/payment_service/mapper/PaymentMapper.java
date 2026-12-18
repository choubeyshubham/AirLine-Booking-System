package in.choubeyshubham.payment_service.mapper;


import in.choubeyshubham.payload.response.PaymentDTO;
import in.choubeyshubham.payment_service.model.Payment;

public class PaymentMapper {

    public static PaymentDTO toDTO(Payment payment) {
        if (payment == null) {
            return null;
        }

        PaymentDTO dto = new PaymentDTO();
        dto.setId(payment.getId());
        dto.setGateway(payment.getProvider());
        dto.setAmount(payment.getAmount());
        dto.setTransactionId(payment.getTransactionId());
        dto.setGatewayPaymentId(payment.getProviderPaymentId());
        dto.setGatewayOrderId(payment.getProviderOrderId());
        dto.setPaymentMethod(payment.getMethod());
        dto.setStatus(payment.getStatus());
        dto.setFailureReason(payment.getFailureReason());
        dto.setUserId(payment.getUserId());
        dto.setBookingId(payment.getBookingId());
        dto.setCompletedAt(payment.getPaidAt());
        dto.setCreatedAt(payment.getCreatedAt());
        dto.setInitiatedAt(payment.getCreatedAt());
        dto.setUpdatedAt(payment.getUpdatedAt());

        return dto;
    }
}
