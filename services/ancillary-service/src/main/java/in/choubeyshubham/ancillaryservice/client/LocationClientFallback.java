package in.choubeyshubham.ancillaryservice.client;

import in.choubeyshubham.exception.AirportException;
import in.choubeyshubham.payload.response.AirportResponse;
import org.springframework.stereotype.Component;

@Component
public class LocationClientFallback implements LocationClient {

    @Override
    public AirportResponse getAirportById(Long id) throws AirportException {
        return null;
    }
}

