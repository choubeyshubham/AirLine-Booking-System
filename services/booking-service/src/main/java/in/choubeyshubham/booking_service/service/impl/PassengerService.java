package in.choubeyshubham.booking_service.service.impl;


import in.choubeyshubham.booking_service.model.Passenger;
import in.choubeyshubham.exception.ResourceNotFoundException;
import in.choubeyshubham.payload.request.PassengerRequest;
import in.choubeyshubham.payload.response.PassengerResponse;

public interface PassengerService {

    PassengerResponse createPassenger(PassengerRequest request, Long userId)
            throws ResourceNotFoundException;

    Passenger findOrCreatePassengerEntity(PassengerRequest request, Long userId);

    Passenger findExistingPassenger(PassengerRequest request);

    boolean existsById(Long id);

    long count();
}
