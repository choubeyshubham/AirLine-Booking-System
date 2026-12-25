package in.choubeyshubham.notificationservice.service;

import in.choubeyshubham.event.BookingConfirmedEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.io.UnsupportedEncodingException;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;

    @Value("${notification.brand-name}")
    private String brandName;

    @Value("${notification.brand-tagline}")
    private String brandTagline;

    @Value("${notification.from-email}")
    private String fromEmail;

    @Value("${notification.from-name}")
    private String fromName;

    @Value("${notification.support-email}")
    private String supportEmail;

    @Value("${notification.support-phone}")
    private String supportPhone;

    @Value("${notification.default-currency}")
    private String defaultCurrency;

    @Value("${notification.checkin-url}")
    private String checkInUrl;

    @Value("${notification.manage-booking-url}")
    private String manageBookingUrl;

    @Value("${notification.faq-url}")
    private String faqUrl;

    @Value("${notification.logo-path}")
    private String logoPath;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DT_FMT   = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    public void sendBookingConfirmation(BookingConfirmedEvent event) throws MessagingException, UnsupportedEncodingException {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

        helper.setFrom(fromEmail, fromName);
        helper.setTo(event.getContactEmail());
        helper.setSubject(buildSubject(event));
        helper.setText(buildHtmlBody(event), true);

        if (event.getAirlineLogo() == null || event.getAirlineLogo().isBlank()) {
            helper.addInline("brandLogo", new ClassPathResource(logoPath), "image/png");
        }

        mailSender.send(message);
    }

    private String buildSubject(BookingConfirmedEvent event) {
        String depDate = event.getDepartureDateTime() != null
                ? event.getDepartureDateTime().format(DATE_FMT) : "";
        String ref = event.getBookingReference() != null ? event.getBookingReference() : "";
        String dep = event.getDepartureAirportCode() != null ? event.getDepartureAirportCode() : "";
        String arr = event.getArrivalAirportCode() != null ? event.getArrivalAirportCode() : "";
        return String.format("%s | Booking Confirmed | %s | %s\u2192%s | %s",
                brandName, ref, dep, arr, depDate);
    }

    private String buildHtmlBody(BookingConfirmedEvent event) {
        Context ctx = new Context(Locale.ENGLISH);

        // Branding & injected config
        String airlineDisplayName = (event.getAirlineName() != null && !event.getAirlineName().isBlank())
                ? event.getAirlineName() : brandName;
        String currency = (event.getCurrency() != null && !event.getCurrency().isBlank())
                ? event.getCurrency() : defaultCurrency;

        ctx.setVariable("brandName", brandName);
        ctx.setVariable("brandTagline", brandTagline);
        ctx.setVariable("airlineDisplayName", airlineDisplayName);
        ctx.setVariable("supportEmail", supportEmail);
        ctx.setVariable("supportPhone", supportPhone);
        ctx.setVariable("checkInUrl", checkInUrl);
        ctx.setVariable("manageBookingUrl", manageBookingUrl);
        ctx.setVariable("faqUrl", faqUrl);
        ctx.setVariable("currency", currency);
        ctx.setVariable("currentYear", Year.now().getValue());

        // Event & scalars
        ctx.setVariable("event", event);
        ctx.setVariable("hasCustomLogo",
                event.getAirlineLogo() != null && !event.getAirlineLogo().isBlank());
        ctx.setVariable("passengerCount",
                event.getPassengers() != null && !event.getPassengers().isEmpty()
                        ? event.getPassengers().size() : 1);

        // Formatted dates / times
        ctx.setVariable("depDate",
                event.getDepartureDateTime() != null ? event.getDepartureDateTime().format(DATE_FMT) : "N/A");
        ctx.setVariable("depTime",
                event.getDepartureDateTime() != null ? event.getDepartureDateTime().format(TIME_FMT) : "N/A");
        ctx.setVariable("arrDate",
                event.getArrivalDateTime() != null ? event.getArrivalDateTime().format(DATE_FMT) : "N/A");
        ctx.setVariable("arrTime",
                event.getArrivalDateTime() != null ? event.getArrivalDateTime().format(TIME_FMT) : "N/A");
        ctx.setVariable("paidAt",
                event.getPaidAt() != null ? event.getPaidAt().format(DT_FMT) : "N/A");
        ctx.setVariable("bookingDate",
                event.getBookingDate() != null ? event.getBookingDate().format(DT_FMT) : "N/A");

        // Fare breakdown helpers
        ctx.setVariable("baseFareTotal", fmt(orZero(event.getBaseFare())));
        ctx.setVariable("taxes",         fmt(orZero(event.getTaxesAndFees())));
        ctx.setVariable("seatFees",      fmt(orZero(event.getSeatFees())));
        ctx.setVariable("ancillaryFees", fmt(orZero(event.getAncillaryFees())));
        ctx.setVariable("mealFees",      fmt(orZero(event.getMealFees())));
        ctx.setVariable("totalAmount",   fmt(orZero(event.getTotalAmount())));

        // Baggage helpers
        ctx.setVariable("hasBaggage",
                event.getCheckinBaggagePieces() != null || event.getCabinBaggagePieces() != null);
        ctx.setVariable("checkinBaggage", baggageLabel(
                event.getCheckinBaggagePieces(), event.getCheckinBaggageWeightPerPiece()));
        ctx.setVariable("cabinBaggage", baggageLabel(
                event.getCabinBaggagePieces(), event.getCabinBaggageWeightPerPiece()));

        // Cabin class display name
        ctx.setVariable("cabinClassDisplay", cabinDisplayName(event.getCabinClass()));

        return templateEngine.process("mail/booking-confirmation", ctx);
    }

    private static double orZero(Double v) {
        return v != null ? v : 0.0;
    }

    private static String fmt(double v) {
        return String.format("%.2f", v);
    }

    private static String baggageLabel(Integer pieces, Double weightPer) {
        if (pieces == null && weightPer == null) return "Not included";
        if (pieces != null && weightPer != null) {
            return pieces + " \u00d7 " + weightPer.intValue() + " kg";
        }
        if (pieces != null) return pieces + " piece(s)";
        return weightPer.intValue() + " kg";
    }

    private static String cabinDisplayName(String cabinClass) {
        if (cabinClass == null) return "Economy";
        return switch (cabinClass) {
            case "ECONOMY"         -> "Economy";
            case "PREMIUM_ECONOMY" -> "Premium Economy";
            case "BUSINESS"        -> "Business";
            case "FIRST"           -> "First Class";
            default                -> cabinClass;
        };
    }
}
