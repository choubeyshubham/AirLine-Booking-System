package in.choubeyshubham.userservice.repository;

import in.choubeyshubham.enums.UserRole;
import in.choubeyshubham.userservice.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Set;

public interface UserRepository extends JpaRepository<User, Long> {

    User findByEmail(String email);

    Set<User> findByRole(UserRole role);
}
