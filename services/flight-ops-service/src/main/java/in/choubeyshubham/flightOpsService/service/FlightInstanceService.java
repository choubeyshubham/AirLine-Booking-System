package in.choubeyshubham.flightOpsService.service;


import in.choubeyshubham.exception.AirportException;
import in.choubeyshubham.payload.request.FlightInstanceRequest;
import in.choubeyshubham.payload.response.FlightInstanceResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface FlightInstanceService {

    FlightInstanceResponse createFlightInstanceWithCabins(
            Long userId,
            FlightInstanceRequest request)
            throws Exception;

    List<FlightInstanceResponse> getFlightInstances();

    FlightInstanceResponse getFlightInstanceById(Long id) throws AirportException;

    Page<FlightInstanceResponse> getByAirlineId(Long airlineId,
                                                Long departureAirportId,
                                                Long arrivalAirportId,
                                                Long flightId,
                                                LocalDate onDate,
                                                Pageable pageable);

    FlightInstanceResponse updateFlightInstance(
            Long id,
            FlightInstanceRequest request) throws AirportException;

    void deleteFlightInstance(Long id);

    Map<Long, FlightInstanceResponse> getFlightInstancesByIds(List<Long> ids);
}
