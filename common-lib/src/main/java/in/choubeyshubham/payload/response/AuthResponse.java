package in.choubeyshubham.payload.response;


import com.fasterxml.jackson.annotation.JsonInclude;
import in.choubeyshubham.dto.UserDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthResponse {
    private String jwt;
    private String message;
    private String title;
    private UserDTO user;
}
