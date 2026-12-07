package in.choubeyshubham.ancillaryservice.services;

import in.choubeyshubham.exception.ResourceNotFoundException;
import in.choubeyshubham.payload.request.AncillaryRequest;
import in.choubeyshubham.payload.response.AncillaryResponse;

import java.util.List;

public interface AncillaryService {

    AncillaryResponse create(Long userId, AncillaryRequest request) throws ResourceNotFoundException;

    AncillaryResponse getById(Long id) throws ResourceNotFoundException;

    List<AncillaryResponse> getAllByAirlineId(Long userId);

    AncillaryResponse update(Long id, AncillaryRequest request) throws ResourceNotFoundException;

    void delete(Long id);
}
