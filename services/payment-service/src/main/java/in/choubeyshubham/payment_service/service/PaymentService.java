package in.choubeyshubham.payment_service.service;


import in.choubeyshubham.exception.PaymentException;
import in.choubeyshubham.payload.request.PaymentInitiateRequest;
import in.choubeyshubham.payload.request.PaymentVerifyRequest;
import in.choubeyshubham.payload.response.PaymentDTO;
import in.choubeyshubham.payload.response.PaymentInitiateResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;

public interface PaymentService {

    PaymentInitiateResponse initiatePayment(PaymentInitiateRequest request) throws PaymentException;

    PaymentDTO verifyPayment(PaymentVerifyRequest request) throws PaymentException;


    Page<PaymentDTO> getAllPayments(Pageable pageable);



    Map<Long, PaymentDTO> getPaymentsByBookingIds(List<Long> bookingIds);
}
