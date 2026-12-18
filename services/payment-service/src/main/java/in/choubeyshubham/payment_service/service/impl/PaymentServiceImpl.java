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
import in.choubeyshubham.payment_service.mapper.PaymentMapper;
import in.choubeyshubham.payment_service.model.Payment;
import in.choubeyshubham.payment_service.repository.PaymentRepository;
import in.choubeyshubham.payment_service.service.PaymentService;
import in.choubeyshubham.payment_service.service.gateway.RazorpayService;
import in.choubeyshubham.payment_service.service.gateway.StripeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private static final String DEFAULT_CURRENCY = "INR";

    private final PaymentRepository paymentRepository;
    private final PaymentEventProducer paymentEventProducer;
    private final RazorpayService razorpayService;
    private final StripeService stripeService;
    private final UserClient userClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentInitiateResponse initiatePayment(PaymentInitiateRequest request, Long userId) throws PaymentException {
        if (userId != null && !userId.equals(request.getUserId())) {
            throw new PaymentException("Authenticated user does not match payment user ID");
        }

        try {
            log.info("Initiating payment for user: {} with gateway: {}",
                    request.getUserId(), request.getGateway());

            Payment existingPayment = paymentRepository.findByBookingId(request.getBookingId())
                    .orElse(null);
            if (existingPayment != null && existingPayment.getStatus() == PaymentStatus.SUCCESS) {
                throw new PaymentException("Payment already completed for this booking");
            }

            // Reuse existing non-SUCCESS payment for this booking to avoid duplicate bookingId rows
            Payment payment = existingPayment != null ? existingPayment : new Payment();
            payment.setUserId(request.getUserId());
            payment.setBookingId(request.getBookingId());
            payment.setAmount(request.getAmount());
            payment.setProvider(request.getGateway());
            payment.setStatus(PaymentStatus.PENDING);
            payment.setTransactionId(generateTransactionId());
            payment.setFailureReason(null);
            payment.setProviderPaymentId(null);
            payment.setProviderOrderId(null);
            payment.setPaidAt(null);
            payment.setMethod(null);

            payment = paymentRepository.save(payment);

            PaymentInitiateResponse response = PaymentInitiateResponse.builder()
                    .paymentId(payment.getId())
                    .gateway(request.getGateway())
                    .transactionId(payment.getTransactionId())
                    .amount(request.getAmount())
                    .currency(DEFAULT_CURRENCY)
                    .description(request.getDescription())
                    .success(true)
                    .message("Payment initiated successfully")
                    .build();

            UserDTO user = userClient.getUserById(payment.getUserId());

            if (request.getGateway() == PaymentGateway.RAZORPAY) {
                if (user == null) {
                    throw new PaymentException("Unable to fetch user details for Razorpay payment");
                }
                PaymentLinkResponse paymentLinkResponse = razorpayService.createPaymentLink(user, payment);
                payment.setProviderOrderId(paymentLinkResponse.getPayment_link_id());
                paymentRepository.save(payment);

                response.setCheckoutUrl(paymentLinkResponse.getPayment_link_url());
                response.setRazorpayOrderId(paymentLinkResponse.getPayment_link_id());
            } else if (request.getGateway() == PaymentGateway.STRIPE) {
                PaymentLinkResponse sessionResponse = stripeService.createCheckoutSession(user, payment);
                payment.setProviderOrderId(sessionResponse.getPayment_link_id());
                paymentRepository.save(payment);

                response.setCheckoutUrl(sessionResponse.getPayment_link_url());
            } else {
                throw new PaymentException("Unsupported payment gateway: " + request.getGateway());
            }

            log.info("Payment initiated successfully with ID: {}", payment.getId());
            return response;

        } catch (PaymentException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error initiating payment: {}", e.getMessage(), e);
            throw new PaymentException("Failed to initiate payment: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentDTO verifyPayment(PaymentVerifyRequest request) throws PaymentException {
        boolean hasRazorpay = hasText(request.getRazorpayPaymentId());
        boolean hasStripe = hasText(request.getStripePaymentIntentId());

        if (hasRazorpay == hasStripe) {
            throw new PaymentException("Provide either razorpayPaymentId or stripePaymentIntentId");
        }

        if (hasRazorpay) {
            return verifyRazorpayPayment(request);
        }
        return verifyStripePayment(request);
    }

    private PaymentDTO verifyRazorpayPayment(PaymentVerifyRequest request) throws PaymentException {
        JSONObject paymentDetails = razorpayService.fetchPaymentDetails(request.getRazorpayPaymentId());
        log.debug("Fetched Razorpay payment details for paymentId={}", request.getRazorpayPaymentId());

        JSONObject notes = paymentDetails.optJSONObject("notes");
        if (notes == null || !hasText(notes.optString("payment_id", ""))) {
            throw new PaymentException("Missing payment_id in Razorpay payment notes");
        }

        long paymentId;
        try {
            paymentId = Long.parseLong(notes.optString("payment_id"));
        } catch (NumberFormatException e) {
            throw new PaymentException("Invalid payment_id in Razorpay payment notes");
        }

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new PaymentException("Payment not found with ID: " + paymentId));

        if (payment.getProvider() != PaymentGateway.RAZORPAY) {
            throw new PaymentException("Payment provider mismatch for payment ID: " + paymentId);
        }

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            log.info("Payment {} is already verified; returning existing record", payment.getId());
            return PaymentMapper.toDTO(payment);
        }

        String failureReason = validateRazorpayDetails(request, paymentDetails, notes, payment);
        String method = paymentDetails.optString("method", "");
        if (hasText(method)) {
            payment.setMethod(method);
        }
        String orderId = paymentDetails.optString("order_id", "");
        if (hasText(orderId) && !hasText(payment.getProviderOrderId())) {
            payment.setProviderOrderId(orderId);
        }

        if (failureReason == null) {
            payment.setProviderPaymentId(request.getRazorpayPaymentId());
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(LocalDateTime.now());
            payment.setFailureReason(null);

            payment = paymentRepository.save(payment);
            log.info("Verified Razorpay payment {} (status={}); publishing completion event",
                    payment.getId(), paymentDetails.optString("status"));
            paymentEventProducer.sendPaymentCompleted(payment);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(failureReason);
            log.error("Razorpay payment verification failed for {}: {}", payment.getId(), failureReason);
            payment = paymentRepository.save(payment);
            paymentEventProducer.sendPaymentFailed(payment);
        }

        return PaymentMapper.toDTO(payment);
    }

    private String validateRazorpayDetails(
            PaymentVerifyRequest request,
            JSONObject paymentDetails,
            JSONObject notes,
            Payment payment) throws PaymentException {

        String noteBookingId = notes.optString("booking_id", "");
        if (hasText(noteBookingId) && !String.valueOf(payment.getBookingId()).equals(noteBookingId)) {
            return "Booking ID mismatch";
        }
        String noteUserId = notes.optString("user_id", "");
        if (hasText(noteUserId) && !String.valueOf(payment.getUserId()).equals(noteUserId)) {
            return "User ID mismatch";
        }

        // Verify Razorpay signature when order or payment-link callback parameters are provided
        if (hasText(request.getRazorpayPaymentLinkId())
                && hasText(request.getRazorpayPaymentLinkStatus())
                && hasText(request.getRazorpaySignature())) {
            if (hasText(payment.getProviderOrderId())
                    && !payment.getProviderOrderId().equals(request.getRazorpayPaymentLinkId())) {
                return "Payment link ID mismatch";
            }
            String refId = hasText(request.getRazorpayPaymentLinkReferenceId())
                    ? request.getRazorpayPaymentLinkReferenceId()
                    : payment.getTransactionId();
            boolean validSig = razorpayService.verifyPaymentLinkSignature(
                    request.getRazorpayPaymentLinkId(),
                    refId,
                    request.getRazorpayPaymentLinkStatus(),
                    request.getRazorpayPaymentId(),
                    request.getRazorpaySignature());
            if (!validSig) {
                return "Invalid Razorpay payment link signature";
            }
        } else if (hasText(request.getRazorpayOrderId())) {
            if (request.getRazorpayOrderId().startsWith("order_")) {
                if (!hasText(request.getRazorpaySignature())) {
                    return "Missing Razorpay signature";
                }
                String actualOrderId = paymentDetails.optString("order_id", "");
                if (hasText(actualOrderId) && !actualOrderId.equals(request.getRazorpayOrderId())) {
                    return "Razorpay order ID mismatch";
                }
                boolean validSig = razorpayService.verifyPaymentSignature(
                        request.getRazorpayOrderId(),
                        request.getRazorpayPaymentId(),
                        request.getRazorpaySignature());
                if (!validSig) {
                    return "Invalid Razorpay signature";
                }
            } else if (request.getRazorpayOrderId().startsWith("plink_")) {
                if (hasText(payment.getProviderOrderId())
                        && !payment.getProviderOrderId().equals(request.getRazorpayOrderId())) {
                    return "Razorpay payment link ID mismatch";
                }
                if (hasText(request.getRazorpaySignature()) && hasText(request.getRazorpayPaymentLinkStatus())) {
                    String refId = hasText(request.getRazorpayPaymentLinkReferenceId())
                            ? request.getRazorpayPaymentLinkReferenceId()
                            : payment.getTransactionId();
                    boolean validSig = razorpayService.verifyPaymentLinkSignature(
                            request.getRazorpayOrderId(),
                            refId,
                            request.getRazorpayPaymentLinkStatus(),
                            request.getRazorpayPaymentId(),
                            request.getRazorpaySignature());
                    if (!validSig) {
                        return "Invalid Razorpay payment link signature";
                    }
                }
            }
        }

        String status = paymentDetails.optString("status", "");
        if (!"captured".equalsIgnoreCase(status)) {
            return "Payment not captured (status: " + status + ")";
        }

        long expectedAmountInPaisa = toSmallestUnit(payment.getAmount());
        long actualAmountInPaisa = paymentDetails.optLong("amount", -1L);
        if (actualAmountInPaisa != expectedAmountInPaisa) {
            return "Payment amount mismatch";
        }

        String currency = paymentDetails.optString("currency", "");
        if (!DEFAULT_CURRENCY.equalsIgnoreCase(currency)) {
            return "Payment currency mismatch";
        }

        return null;
    }

    private PaymentDTO verifyStripePayment(PaymentVerifyRequest request) throws PaymentException {
        PaymentIntent intent = stripeService.fetchPaymentIntent(request.getStripePaymentIntentId());

        Payment payment = resolveStripePayment(request.getStripePaymentIntentId(), intent);

        if (payment.getProvider() != PaymentGateway.STRIPE) {
            throw new PaymentException("Payment provider mismatch for payment ID: " + payment.getId());
        }

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            log.info("Payment {} is already verified; returning existing record", payment.getId());
            return PaymentMapper.toDTO(payment);
        }

        if (intent.getPaymentMethodTypes() != null && !intent.getPaymentMethodTypes().isEmpty()) {
            payment.setMethod(intent.getPaymentMethodTypes().get(0));
        }

        String failureReason = validateStripeIntent(intent, payment);
        if (failureReason == null) {
            payment.setProviderPaymentId(intent.getId());
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(LocalDateTime.now());
            payment.setFailureReason(null);

            payment = paymentRepository.save(payment);
            log.info("Verified Stripe payment {} (status={}); publishing completion event",
                    payment.getId(), intent.getStatus());
            paymentEventProducer.sendPaymentCompleted(payment);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(failureReason);
            log.error("Stripe payment verification failed for {}: {}", payment.getId(), failureReason);
            payment = paymentRepository.save(payment);
            paymentEventProducer.sendPaymentFailed(payment);
        }

        return PaymentMapper.toDTO(payment);
    }

    private Payment resolveStripePayment(String requestId, PaymentIntent intent) throws PaymentException {
        Map<String, String> metadata = intent.getMetadata();
        if (metadata != null && hasText(metadata.get("payment_id"))) {
            try {
                long paymentId = Long.parseLong(metadata.get("payment_id"));
                return paymentRepository.findById(paymentId)
                        .orElseThrow(() -> new PaymentException("Payment not found with ID: " + paymentId));
            } catch (NumberFormatException e) {
                throw new PaymentException("Invalid payment_id in Stripe PaymentIntent metadata");
            }
        }

        return paymentRepository.findByProviderOrderId(requestId)
                .or(() -> paymentRepository.findByProviderPaymentId(intent.getId()))
                .orElseThrow(() -> new PaymentException("Payment not found for Stripe reference: " + requestId));
    }

    private String validateStripeIntent(PaymentIntent intent, Payment payment) {
        if (!"succeeded".equalsIgnoreCase(intent.getStatus())) {
            return "Stripe payment not succeeded (status: " + intent.getStatus() + ")";
        }

        long expectedAmount = toSmallestUnit(payment.getAmount());
        if (intent.getAmount() == null || intent.getAmount() != expectedAmount) {
            return "Payment amount mismatch";
        }

        if (!DEFAULT_CURRENCY.equalsIgnoreCase(intent.getCurrency())) {
            return "Payment currency mismatch";
        }

        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentDTO getPaymentByBookingId(Long bookingId) throws ResourceNotFoundException {
        Payment payment = paymentRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for booking ID: " + bookingId));
        return PaymentMapper.toDTO(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaymentDTO> getAllPayments(Pageable pageable) {
        return paymentRepository.findAll(pageable)
                .map(PaymentMapper::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaymentDTO> getPaymentsByUserId(Long userId, Pageable pageable) {
        return paymentRepository.findByUserId(userId, pageable)
                .map(PaymentMapper::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, PaymentDTO> getPaymentsByBookingIds(List<Long> bookingIds) {
        if (bookingIds == null || bookingIds.isEmpty()) {
            return Map.of();
        }
        return paymentRepository.findByBookingIdIn(bookingIds).stream()
                .collect(Collectors.toMap(
                        Payment::getBookingId,
                        PaymentMapper::toDTO,
                        (existing, replacement) -> replacement.getStatus() == PaymentStatus.SUCCESS ? replacement : existing));
    }

    private long toSmallestUnit(Double amount) {
        return BigDecimal.valueOf(amount)
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String generateTransactionId() {
        return "TXN_" + System.currentTimeMillis() + "_" +
                UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
