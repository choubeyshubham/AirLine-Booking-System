package in.choubeyshubham.seatservice.client;


import in.choubeyshubham.payload.response.AircraftResponse;
import in.choubeyshubham.payload.response.AirlineResponse;
import org.springframework.stereotype.Component;

@Component
public class AirlineClientFallback implements AirlineClient {

    @Override
    public AirlineResponse getAirlineByOwner(Long userId) {
        throw new IllegalStateException(
                "airline-core-service is unavailable: cannot fetch airline for user " + userId);
    }

    @Override
    public AircraftResponse getAircraftById(Long id) {
        throw new IllegalStateException(
                "airline-core-service is unavailable: cannot fetch aircraft " + id);
    }
}
