package in.choubeyshubham.locationservice.service;

import in.choubeyshubham.exception.AirportException;
import in.choubeyshubham.exception.CityException;
import in.choubeyshubham.payload.request.AirportRequest;
import in.choubeyshubham.payload.response.AirportResponse;

import java.util.List;


public interface AirportService {

    AirportResponse createAirport(AirportRequest request) throws AirportException, CityException;
    List<AirportResponse> createBulkAirports(List<AirportRequest> requests) throws AirportException, CityException;
    AirportResponse getAirportById(Long id);

    List<AirportResponse> getAllAirports();
    AirportResponse updateAirport(Long id, AirportRequest request) throws AirportException, CityException;
    void deleteAirport(Long id) throws AirportException;
    List<AirportResponse> getAirportsByCityId(Long cityId);
}
