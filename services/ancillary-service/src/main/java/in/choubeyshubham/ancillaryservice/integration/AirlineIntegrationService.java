package in.choubeyshubham.ancillaryservice.integration;

import in.choubeyshubham.payload.response.AircraftResponse;

public interface AirlineIntegrationService {
    Long getAirlineIdForUser(Long userId);
    AircraftResponse getAircraftById(Long aircraftId);
}

