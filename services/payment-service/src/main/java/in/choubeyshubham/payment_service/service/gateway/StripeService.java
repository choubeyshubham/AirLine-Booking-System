package in.choubeyshubham.payment_service.service.gateway;

import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.checkout.SessionCreateParams;
import in.choubeyshubham.dto.UserDTO;
import in.choubeyshubham.exception.PaymentException;
import in.choubeyshubham.payload.response.PaymentLinkResponse;
import in.choubeyshubham.payment_service.model.Payment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
@Slf4j
public class StripeService {

    private static final String PLACEHOLDER_KEY = "your stripe api key";

    @Value("${stripe.api.key}")
    private String stripeApiKey;

    @Value("${stripe.callback.base-url:${razorpay.callback.base-url:http://localhost:5173}}")
    private String callbackBaseUrl;

    public PaymentLinkResponse createCheckoutSession(UserDTO user, Payment payment) throws PaymentException {
        if (!isConfigured()) {
            throw new PaymentException("Stripe is not configured. Please set a valid API key.");
        }

        try {
            long amountInSmallestUnit = BigDecimal.valueOf(payment.getAmount())
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();

            String successUrl = callbackBaseUrl + "/booking-success/" + payment.getBookingId()
                    + "?session_id={CHECKOUT_SESSION_ID}";
            String cancelUrl = callbackBaseUrl + "/payment-cancelled/" + payment.getId();

            SessionCreateParams.Builder paramsBuilder = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(successUrl)
                    .setCancelUrl(cancelUrl)
                    .setClientReferenceId(payment.getTransactionId())
                    .putMetadata("payment_id", String.valueOf(payment.getId()))
                    .putMetadata("booking_id", String.valueOf(payment.getBookingId()))
                    .putMetadata("user_id", String.valueOf(payment.getUserId()))
                    .setPaymentIntentData(
                            SessionCreateParams.PaymentIntentData.builder()
                                    .putMetadata("payment_id", String.valueOf(payment.getId()))
                                    .putMetadata("booking_id", String.valueOf(payment.getBookingId()))
                                    .putMetadata("user_id", String.valueOf(payment.getUserId()))
                                    .build()
                    )
                    .addLineItem(
                            SessionCreateParams.LineItem.builder()
                                    .setQuantity(1L)
                                    .setPriceData(
                                            SessionCreateParams.LineItem.PriceData.builder()
                                                    .setCurrency("inr")
                                                    .setUnitAmount(amountInSmallestUnit)
                                                    .setProductData(
                                                            SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                                                    .setName("Flight Booking #" + payment.getBookingId())
                                                                    .setDescription("Transaction " + payment.getTransactionId())
                                                                    .build()
                                                    )
                                                    .build()
                                    )
                                    .build()
                    );

            if (user != null && user.getEmail() != null && !user.getEmail().isBlank()) {
                paramsBuilder.setCustomerEmail(user.getEmail());
            }

            Session session = Session.create(paramsBuilder.build(), requestOptions());

            PaymentLinkResponse response = new PaymentLinkResponse();
            response.setPayment_link_url(session.getUrl());
            response.setPayment_link_id(session.getId());
            return response;
        } catch (StripeException | ArithmeticException e) {
            throw new PaymentException("Failed to create Stripe checkout session: " + e.getMessage());
        }
    }

    public PaymentIntent fetchPaymentIntent(String paymentIntentOrSessionId) throws PaymentException {
        if (!isConfigured()) {
            throw new PaymentException("Stripe is not configured. Please set a valid API key.");
        }

        log.info("Fetching Stripe payment details for id={}", paymentIntentOrSessionId);

        try {
            RequestOptions options = requestOptions();
            String paymentIntentId = paymentIntentOrSessionId;
            if (paymentIntentOrSessionId.startsWith("cs_")) {
                Session session = Session.retrieve(paymentIntentOrSessionId, options);
                paymentIntentId = session.getPaymentIntent();
                if (paymentIntentId == null || paymentIntentId.isBlank()) {
                    throw new PaymentException("Stripe Checkout Session has no PaymentIntent yet: " + paymentIntentOrSessionId);
                }
            }
            return PaymentIntent.retrieve(paymentIntentId, options);
        } catch (StripeException e) {
            throw new PaymentException("Failed to fetch Stripe payment details: " + e.getMessage());
        }
    }

    public boolean isConfigured() {
        return stripeApiKey != null && !stripeApiKey.isBlank()
                && !PLACEHOLDER_KEY.equalsIgnoreCase(stripeApiKey.trim());
    }

    private RequestOptions requestOptions() {
        return RequestOptions.builder()
                .setApiKey(stripeApiKey)
                .build();
    }
}
