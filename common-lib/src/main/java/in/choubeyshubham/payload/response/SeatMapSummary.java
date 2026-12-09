package in.choubeyshubham.payload.response;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeatMapSummary {
    private int totalRows;
    private int rightSeatsPerRow;
    private int leftSeatsPerRow;
}
