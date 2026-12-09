package in.choubeyshubham.flightOpsService.service;


import in.choubeyshubham.payload.request.FlightSearchRequest;
import in.choubeyshubham.payload.response.FlightInstanceResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;


public interface FlightSearchService {

    Page<FlightInstanceResponse> searchFlights(
            FlightSearchRequest request,
            Pageable pageable
    );

}
