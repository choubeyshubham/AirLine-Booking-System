package in.choubeyshubham.payment_service.service.gateway;


import com.razorpay.PaymentLink;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import in.choubeyshubham.dto.UserDTO;
import in.choubeyshubham.exception.PaymentException;
import in.choubeyshubham.payload.response.PaymentLinkResponse;
import in.choubeyshubham.payment_service.model.Payment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
@Slf4j
public class RazorpayService {

    private static final String PLACEHOLDER_KEY = "your razorpay key";
    private static final String PLACEHOLDER_SECRET = "your razorpay secret";

    @Value("${razorpay.api.key}")
    private String razorpayKeyId;

    @Value("${razorpay.api.secret}")
    private String razorpayKeySecret;

    @Value("${razorpay.callback.base-url}")
    private String callbackBaseUrl;

    public PaymentLinkResponse createPaymentLink(
            UserDTO user,
            Payment payment) throws PaymentException {

        if (!isConfigured()) {
            throw new PaymentException("Razorpay is not configured. Please set valid API key and secret.");
        }
        if (user == null) {
            throw new PaymentException("User details are required to create a Razorpay payment link.");
        }

        try {
            RazorpayClient razorpay = new RazorpayClient(razorpayKeyId, razorpayKeySecret);

            // Convert amount to paisa (1 INR = 100 paisa)
            long amountInPaisa = BigDecimal.valueOf(payment.getAmount())
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();

            JSONObject paymentLinkRequest = new JSONObject();
            paymentLinkRequest.put("amount", amountInPaisa);
            paymentLinkRequest.put("currency", "INR");
            paymentLinkRequest.put("reference_id", payment.getTransactionId());
            paymentLinkRequest.put("description", payment.getTransactionId());

            // Customer details
            JSONObject customer = new JSONObject();
            customer.put("name", user.getFullName());
            customer.put("email", user.getEmail());
            if (user.getPhone() != null) {
                customer.put("contact", user.getPhone());
            }
            paymentLinkRequest.put("customer", customer);

            // Notification settings
            JSONObject notify = new JSONObject();
            notify.put("email", user.getEmail() != null);
            notify.put("sms", user.getPhone() != null);
            paymentLinkRequest.put("notify", notify);

            // Enable reminders
            paymentLinkRequest.put("reminder_enable", true);

            // Callback configuration
            String successUrl = callbackBaseUrl + "/booking-success/" + payment.getBookingId();
            paymentLinkRequest.put("callback_url", successUrl);
            paymentLinkRequest.put("callback_method", "get");

            // Additional metadata for tracking
            JSONObject notes = new JSONObject();
            notes.put("user_id", user.getId());
            notes.put("payment_id", payment.getId());
            notes.put("booking_id", payment.getBookingId());
            paymentLinkRequest.put("notes", notes);

            // Create payment link
            PaymentLink paymentLink = razorpay.paymentLink.create(paymentLinkRequest);

            String paymentUrl = paymentLink.get("short_url");
            String paymentLinkId = paymentLink.get("id");

            PaymentLinkResponse response = new PaymentLinkResponse();
            response.setPayment_link_url(paymentUrl);
            response.setPayment_link_id(paymentLinkId);

            return response;

        } catch (RazorpayException | ArithmeticException e) {
            throw new PaymentException("Failed to create payment link: " + e.getMessage());
        }
    }

    public JSONObject fetchPaymentDetails(String paymentId) throws PaymentException {
        if (!isConfigured()) {
            throw new PaymentException("Razorpay is not configured. Please set valid API key and secret.");
        }

        log.info("Fetching Razorpay payment details for paymentId={}", paymentId);

        try {
            RazorpayClient razorpay = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
            com.razorpay.Payment payment = razorpay.payments.fetch(paymentId);
            return payment.toJson();
        } catch (RazorpayException e) {
            throw new PaymentException("Failed to fetch payment details: " + e.getMessage());
        }
    }

    public boolean verifyPaymentSignature(String orderId, String paymentId, String signature) throws PaymentException {
        if (!isConfigured()) {
            throw new PaymentException("Razorpay is not configured. Please set valid API key and secret.");
        }
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", orderId);
            attributes.put("razorpay_payment_id", paymentId);
            attributes.put("razorpay_signature", signature);
            return Utils.verifyPaymentSignature(attributes, razorpayKeySecret);
        } catch (RazorpayException e) {
            log.warn("Razorpay payment signature verification error for paymentId={}: {}", paymentId, e.getMessage());
            return false;
        }
    }

    public boolean verifyPaymentLinkSignature(
            String paymentLinkId,
            String paymentLinkReferenceId,
            String paymentLinkStatus,
            String paymentId,
            String signature) throws PaymentException {
        if (!isConfigured()) {
            throw new PaymentException("Razorpay is not configured. Please set valid API key and secret.");
        }
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("payment_link_id", paymentLinkId);
            attributes.put("payment_link_reference_id", paymentLinkReferenceId);
            attributes.put("payment_link_status", paymentLinkStatus);
            attributes.put("razorpay_payment_id", paymentId);
            attributes.put("razorpay_signature", signature);
            return Utils.verifyPaymentLink(attributes, razorpayKeySecret);
        } catch (RazorpayException e) {
            log.warn("Razorpay payment link signature verification error for paymentId={}: {}", paymentId, e.getMessage());
            return false;
        }
    }

    public boolean isConfigured() {
        return razorpayKeyId != null && !razorpayKeyId.isBlank()
                && !PLACEHOLDER_KEY.equalsIgnoreCase(razorpayKeyId.trim())
                && razorpayKeySecret != null && !razorpayKeySecret.isBlank()
                && !PLACEHOLDER_SECRET.equalsIgnoreCase(razorpayKeySecret.trim());
    }
}
