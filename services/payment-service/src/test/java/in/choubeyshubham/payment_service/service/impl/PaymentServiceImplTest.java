package in.choubeyshubham.payment_service.service.impl;

import com.stripe.model.PaymentIntent;
import in.choubeyshubham.dto.UserDTO;
import in.choubeyshubham.enums.PaymentGateway;
import in.choubeyshubham.enums.PaymentStatus;
import in.choubeyshubham.exception.PaymentException;
import in.choubeyshubham.exception.ResourceNotFoundException;
import in.choubeyshubham.payload.request.PaymentInitiateRequest;
import in.choubeyshubham.payload.request.PaymentVerifyRequest;
import in.choubeyshubham.payload.response.PaymentDTO;
import in.choubeyshubham.payload.response.PaymentInitiateResponse;
import in.choubeyshubham.payload.response.PaymentLinkResponse;
import in.choubeyshubham.payment_service.client.UserClient;
import in.choubeyshubham.payment_service.event.PaymentEventProducer;
import in.choubeyshubham.payment_service.model.Payment;
import in.choubeyshubham.payment_service.repository.PaymentRepository;
import in.choubeyshubham.payment_service.service.gateway.RazorpayService;
import in.choubeyshubham.payment_service.service.gateway.StripeService;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private PaymentEventProducer paymentEventProducer;
    @Mock
    private RazorpayService razorpayService;
    @Mock
    private StripeService stripeService;
    @Mock
    private UserClient userClient;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    @Test
    void initiatePayment_razorpaySuccess_persistsOrderIdAndCurrency() throws Exception {
        PaymentInitiateRequest request = PaymentInitiateRequest.builder()
                .userId(10L)
                .bookingId(20L)
                .gateway(PaymentGateway.RAZORPAY)
                .amount(1500.50)
                .description("Booking #20")
                .build();

        UserDTO user = new UserDTO();
        user.setId(10L);
        user.setFullName("Test User");
        user.setEmail("test@example.com");

        when(paymentRepository.findByBookingId(20L)).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(100L);
            }
            return p;
        });
        when(userClient.getUserById(10L)).thenReturn(user);
        when(razorpayService.createPaymentLink(eq(user), any(Payment.class)))
                .thenReturn(new PaymentLinkResponse("https://rzp.io/l/test", "plink_123"));

        PaymentInitiateResponse response = paymentService.initiatePayment(request, 10L);

        assertThat(response.getPaymentId()).isEqualTo(100L);
        assertThat(response.getCurrency()).isEqualTo("INR");
        assertThat(response.getCheckoutUrl()).isEqualTo("https://rzp.io/l/test");
        assertThat(response.getRazorpayOrderId()).isEqualTo("plink_123");
        assertThat(response.getAmount()).isEqualTo(1500.50);

        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository, times(2)).save(captor.capture());
        assertThat(captor.getValue().getProviderOrderId()).isEqualTo("plink_123");
    }

    @Test
    void initiatePayment_stripeSuccess_usesStripeService() throws Exception {
        PaymentInitiateRequest request = PaymentInitiateRequest.builder()
                .userId(10L)
                .bookingId(21L)
                .gateway(PaymentGateway.STRIPE)
                .amount(2500.00)
                .description("Booking #21")
                .build();

        when(paymentRepository.findByBookingId(21L)).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(101L);
            }
            return p;
        });
        when(userClient.getUserById(10L)).thenReturn(new UserDTO());
        when(stripeService.createCheckoutSession(any(), any(Payment.class)))
                .thenReturn(new PaymentLinkResponse("https://checkout.stripe.com/c/pay/cs_123", "cs_123"));

        PaymentInitiateResponse response = paymentService.initiatePayment(request, 10L);

        assertThat(response.getCheckoutUrl()).isEqualTo("https://checkout.stripe.com/c/pay/cs_123");
        assertThat(response.getCurrency()).isEqualTo("INR");
    }

    @Test
    void initiatePayment_headerUserMismatch_throwsPaymentException() {
        PaymentInitiateRequest request = PaymentInitiateRequest.builder()
                .userId(10L)
                .bookingId(20L)
                .gateway(PaymentGateway.RAZORPAY)
                .amount(100.0)
                .build();

        assertThatThrownBy(() -> paymentService.initiatePayment(request, 99L))
                .isInstanceOf(PaymentException.class)
                .hasMessageContaining("does not match");
    }

    @Test
    void initiatePayment_existingSuccessfulPayment_throwsPaymentException() {
        PaymentInitiateRequest request = PaymentInitiateRequest.builder()
                .userId(10L)
                .bookingId(20L)
                .gateway(PaymentGateway.RAZORPAY)
                .amount(100.0)
                .build();

        Payment existing = Payment.builder().id(1L).bookingId(20L).status(PaymentStatus.SUCCESS).build();
        when(paymentRepository.findByBookingId(20L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> paymentService.initiatePayment(request, 10L))
                .isInstanceOf(PaymentException.class)
                .hasMessageContaining("already completed");
    }

    @Test
    void initiatePayment_existingFailedPayment_reusesSameRecord() throws Exception {
        PaymentInitiateRequest request = PaymentInitiateRequest.builder()
                .userId(10L)
                .bookingId(20L)
                .gateway(PaymentGateway.RAZORPAY)
                .amount(500.0)
                .build();

        Payment failed = Payment.builder()
                .id(55L)
                .userId(10L)
                .bookingId(20L)
                .status(PaymentStatus.FAILED)
                .failureReason("Old error")
                .build();

        UserDTO user = new UserDTO();
        user.setId(10L);

        when(paymentRepository.findByBookingId(20L)).thenReturn(Optional.of(failed));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userClient.getUserById(10L)).thenReturn(user);
        when(razorpayService.createPaymentLink(eq(user), any(Payment.class)))
                .thenReturn(new PaymentLinkResponse("https://rzp.io/l/retry", "plink_retry"));

        PaymentInitiateResponse response = paymentService.initiatePayment(request, 10L);

        assertThat(response.getPaymentId()).isEqualTo(55L);
        assertThat(failed.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(failed.getFailureReason()).isNull();
    }

    @Test
    void initiatePayment_nullUserFromFallback_throwsPaymentException() throws Exception {
        PaymentInitiateRequest request = PaymentInitiateRequest.builder()
                .userId(10L)
                .bookingId(20L)
                .gateway(PaymentGateway.RAZORPAY)
                .amount(500.0)
                .build();

        when(paymentRepository.findByBookingId(20L)).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userClient.getUserById(10L)).thenReturn(null);

        assertThatThrownBy(() -> paymentService.initiatePayment(request, 10L))
                .isInstanceOf(PaymentException.class)
                .hasMessageContaining("Unable to fetch user details");
    }

    @Test
    void verifyPayment_razorpayValidSignatureAndAmount_marksSuccess() throws Exception {
        Payment payment = Payment.builder()
                .id(100L)
                .userId(10L)
                .bookingId(20L)
                .amount(1500.50)
                .provider(PaymentGateway.RAZORPAY)
                .status(PaymentStatus.PENDING)
                .transactionId("TXN_1")
                .build();

        JSONObject notes = new JSONObject()
                .put("payment_id", "100")
                .put("booking_id", "20")
                .put("user_id", "10");
        JSONObject details = new JSONObject()
                .put("status", "captured")
                .put("amount", 150050L)
                .put("currency", "INR")
                .put("method", "upi")
                .put("order_id", "order_abc")
                .put("notes", notes);

        PaymentVerifyRequest req = new PaymentVerifyRequest();
        req.setRazorpayPaymentId("pay_xyz");
        req.setRazorpayOrderId("order_abc");
        req.setRazorpaySignature("sig_ok");

        when(razorpayService.fetchPaymentDetails("pay_xyz")).thenReturn(details);
        when(paymentRepository.findById(100L)).thenReturn(Optional.of(payment));
        when(razorpayService.verifyPaymentSignature("order_abc", "pay_xyz", "sig_ok")).thenReturn(true);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentDTO dto = paymentService.verifyPayment(req);

        assertThat(dto.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(dto.getAmount()).isEqualTo(1500.50);
        assertThat(dto.getPaymentMethod()).isEqualTo("upi");
        assertThat(dto.getGatewayPaymentId()).isEqualTo("pay_xyz");
        verify(paymentEventProducer).sendPaymentCompleted(payment);
    }

    @Test
    void verifyPayment_razorpayAmountMismatch_marksFailed() throws Exception {
        Payment payment = Payment.builder()
                .id(100L)
                .userId(10L)
                .bookingId(20L)
                .amount(1500.00)
                .provider(PaymentGateway.RAZORPAY)
                .status(PaymentStatus.PENDING)
                .build();

        JSONObject notes = new JSONObject().put("payment_id", "100");
        JSONObject details = new JSONObject()
                .put("status", "captured")
                .put("amount", 10000L)
                .put("currency", "INR")
                .put("order_id", "order_abc")
                .put("notes", notes);

        PaymentVerifyRequest req = new PaymentVerifyRequest();
        req.setRazorpayPaymentId("pay_xyz");
        req.setRazorpayOrderId("order_abc");
        req.setRazorpaySignature("sig_ok");

        when(razorpayService.fetchPaymentDetails("pay_xyz")).thenReturn(details);
        when(paymentRepository.findById(100L)).thenReturn(Optional.of(payment));
        when(razorpayService.verifyPaymentSignature("order_abc", "pay_xyz", "sig_ok")).thenReturn(true);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentDTO dto = paymentService.verifyPayment(req);

        assertThat(dto.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(dto.getFailureReason()).isEqualTo("Payment amount mismatch");
        verify(paymentEventProducer).sendPaymentFailed(payment);
        verify(paymentEventProducer, never()).sendPaymentCompleted(any());
    }

    @Test
    void verifyPayment_alreadySuccess_isIdempotent() throws Exception {
        LocalDateTime paidAt = LocalDateTime.now().minusMinutes(5);
        Payment payment = Payment.builder()
                .id(100L)
                .userId(10L)
                .bookingId(20L)
                .amount(1500.00)
                .provider(PaymentGateway.RAZORPAY)
                .status(PaymentStatus.SUCCESS)
                .paidAt(paidAt)
                .build();

        JSONObject details = new JSONObject()
                .put("notes", new JSONObject().put("payment_id", "100"));

        PaymentVerifyRequest req = new PaymentVerifyRequest();
        req.setRazorpayPaymentId("pay_xyz");

        when(razorpayService.fetchPaymentDetails("pay_xyz")).thenReturn(details);
        when(paymentRepository.findById(100L)).thenReturn(Optional.of(payment));

        PaymentDTO dto = paymentService.verifyPayment(req);

        assertThat(dto.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(dto.getCompletedAt()).isEqualTo(paidAt);
        verify(paymentRepository, never()).save(any());
        verifyNoInteractions(paymentEventProducer);
    }

    @Test
    void verifyPayment_stripeSuccess_marksSuccess() throws Exception {
        Payment payment = Payment.builder()
                .id(200L)
                .userId(10L)
                .bookingId(30L)
                .amount(2500.00)
                .provider(PaymentGateway.STRIPE)
                .status(PaymentStatus.PENDING)
                .build();

        PaymentIntent intent = new PaymentIntent();
        intent.setId("pi_123");
        intent.setStatus("succeeded");
        intent.setAmount(250000L);
        intent.setCurrency("inr");
        intent.setMetadata(Map.of("payment_id", "200"));
        intent.setPaymentMethodTypes(List.of("card"));

        PaymentVerifyRequest req = new PaymentVerifyRequest();
        req.setStripePaymentIntentId("cs_123");

        when(stripeService.fetchPaymentIntent("cs_123")).thenReturn(intent);
        when(paymentRepository.findById(200L)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentDTO dto = paymentService.verifyPayment(req);

        assertThat(dto.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(dto.getGatewayPaymentId()).isEqualTo("pi_123");
        assertThat(dto.getPaymentMethod()).isEqualTo("card");
        verify(paymentEventProducer).sendPaymentCompleted(payment);
    }

    @Test
    void getPaymentByBookingId_notFound_throwsResourceNotFoundException() {
        when(paymentRepository.findByBookingId(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getPaymentByBookingId(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
