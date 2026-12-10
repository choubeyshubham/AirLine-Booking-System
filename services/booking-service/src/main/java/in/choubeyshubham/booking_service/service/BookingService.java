package in.choubeyshubham.booking_service.service;

import in.choubeyshubham.enums.BookingStatus;
import in.choubeyshubham.exception.PaymentException;
import in.choubeyshubham.exception.ResourceNotFoundException;
import in.choubeyshubham.payload.request.BookingRequest;
import in.choubeyshubham.payload.response.BookingResponse;
import in.choubeyshubham.payload.response.BookingStatisticsResponse;
import in.choubeyshubham.payload.response.PaymentInitiateResponse;

import java.util.List;

public interface BookingService {

    PaymentInitiateResponse createBooking(BookingRequest request, Long userId)
            throws ResourceNotFoundException, PaymentException;

    BookingResponse updateBooking(Long id, BookingRequest request)
            throws ResourceNotFoundException;

    BookingResponse getBookingById(Long id) throws ResourceNotFoundException;



    List<BookingResponse> getBookingsByAirline(
            Long userId,
            String searchQuery,
            BookingStatus status,
            Long flightInstanceId,
            String sortDirection
    );

    List<BookingResponse> getBookingsByUser(Long userId);

    BookingResponse cancelBooking(Long id) throws ResourceNotFoundException;

    void deleteBooking(Long id) throws ResourceNotFoundException;

    boolean existsById(Long id);

    long count();

    long countByFlightId(Long flightId);

    BookingStatisticsResponse getBookingStatisticsForAirline(Long airlineId);
}
