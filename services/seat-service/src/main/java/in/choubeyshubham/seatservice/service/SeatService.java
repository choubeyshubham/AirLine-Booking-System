package in.choubeyshubham.seatservice.service;

import in.choubeyshubham.payload.request.SeatRequest;
import in.choubeyshubham.payload.response.SeatResponse;

import java.util.List;

public interface SeatService {


    void generateSeats(Long seatMapId) throws Exception;
    SeatResponse getSeatById(Long id);
    List<SeatResponse> getAll();
    SeatResponse updateSeat(Long id, SeatRequest request);

}
