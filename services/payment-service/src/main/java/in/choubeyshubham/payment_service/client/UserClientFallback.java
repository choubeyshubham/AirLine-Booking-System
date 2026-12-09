package in.choubeyshubham.payment_service.client;

import in.choubeyshubham.dto.UserDTO;
import in.choubeyshubham.exception.UserException;
import org.springframework.stereotype.Component;

@Component
public class UserClientFallback implements UserClient {

    @Override
    public UserDTO getUserById(Long userId) throws UserException {
        return null;
    }
}
