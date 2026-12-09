package in.choubeyshubham.flightOpsService.service;

import in.choubeyshubham.exception.AirportException;
import in.choubeyshubham.payload.request.FlightScheduleRequest;
import in.choubeyshubham.payload.response.FlightScheduleResponse;

import java.util.List;


public interface FlightScheduleService {

    FlightScheduleResponse createFlightSchedule(Long userId, FlightScheduleRequest request) throws Exception;
    FlightScheduleResponse getFlightScheduleById(Long id) throws AirportException;

    List<FlightScheduleResponse> getFlightScheduleByAirline(Long userId);

    FlightScheduleResponse updateFlightSchedule(Long id, FlightScheduleRequest request) throws AirportException;

    void deleteFlightSchedule(Long id);
}
