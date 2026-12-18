package in.choubeyshubham.payment_service.controller;

import in.choubeyshubham.enums.PaymentGateway;
import in.choubeyshubham.enums.PaymentStatus;
import in.choubeyshubham.exception.PaymentException;
import in.choubeyshubham.exception.ResourceNotFoundException;
import in.choubeyshubham.payload.response.PaymentDTO;
import in.choubeyshubham.payload.response.PaymentInitiateResponse;
import in.choubeyshubham.payment_service.exception.GlobalExceptionHandler;
import in.choubeyshubham.payment_service.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PaymentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private PaymentController paymentController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(paymentController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getPaymentByBookingId_returnsPayment() throws Exception {
        PaymentDTO dto = new PaymentDTO();
        dto.setId(1L);
        dto.setBookingId(20L);
        dto.setStatus(PaymentStatus.SUCCESS);
        dto.setAmount(1200.50);

        when(paymentService.getPaymentByBookingId(20L)).thenReturn(dto);

        mockMvc.perform(get("/api/payments/booking/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(20))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.amount").value(1200.50));
    }

    @Test
    void getPaymentByBookingId_notFound_returns404() throws Exception {
        when(paymentService.getPaymentByBookingId(999L))
                .thenThrow(new ResourceNotFoundException("Payment not found for booking ID: 999"));

        mockMvc.perform(get("/api/payments/booking/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Payment not found for booking ID: 999"));
    }

    @Test
    void initiatePayment_paymentException_returns400() throws Exception {
        when(paymentService.initiatePayment(any(), eq(10L)))
                .thenThrow(new PaymentException("Authenticated user does not match payment user ID"));

        String body = """
                {
                  "userId": 99,
                  "bookingId": 20,
                  "gateway": "RAZORPAY",
                  "amount": 500.0
                }
                """;

        mockMvc.perform(post("/api/payments/initiate")
                        .header("X-User-Id", "10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Authenticated user does not match payment user ID"));
    }

    @Test
    void initiatePayment_success_passesHeaderUserId() throws Exception {
        PaymentInitiateResponse response = PaymentInitiateResponse.builder()
                .paymentId(1L)
                .gateway(PaymentGateway.RAZORPAY)
                .currency("INR")
                .success(true)
                .build();

        when(paymentService.initiatePayment(any(), eq(10L))).thenReturn(response);

        String body = """
                {
                  "userId": 10,
                  "bookingId": 20,
                  "gateway": "RAZORPAY",
                  "amount": 500.0
                }
                """;

        mockMvc.perform(post("/api/payments/initiate")
                        .header("X-User-Id", "10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentId").value(1))
                .andExpect(jsonPath("$.currency").value("INR"));
    }

    @Test
    void getAllPayments_nonAdmin_scopesByUserIdAndSanitizesSortBy() throws Exception {
        when(paymentService.getPaymentsByUserId(eq(10L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/payments")
                        .header("X-User-Id", "10")
                        .param("sortBy", "nonExistentField"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(paymentService).getPaymentsByUserId(eq(10L), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort().getOrderFor("createdAt")).isNotNull();
    }

    @Test
    void getAllPayments_admin_returnsAllPayments() throws Exception {
        when(paymentService.getAllPayments(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/payments")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_SYSTEM_ADMIN"))
                .andExpect(status().isOk());

        verify(paymentService).getAllPayments(any(Pageable.class));
    }
}
