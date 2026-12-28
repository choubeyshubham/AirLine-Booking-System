package in.choubeyshubham.service;

import in.choubeyshubham.exception.ResourceNotFoundException;
import in.choubeyshubham.payload.request.AircraftRequest;
import in.choubeyshubham.payload.response.AircraftResponse;

import java.util.List;

public interface AircraftService {

    AircraftResponse getAircraftById(Long id) throws ResourceNotFoundException;

    List<AircraftResponse> listAllAircraftsByOwner(Long ownerId);

    AircraftResponse createAircraft(AircraftRequest request,
                                    Long ownerId) throws ResourceNotFoundException;

    AircraftResponse updateAircraft(Long id, AircraftRequest request, Long ownerId) throws ResourceNotFoundException;

    void deleteAircraft(Long id, Long ownerId) throws ResourceNotFoundException;
}
