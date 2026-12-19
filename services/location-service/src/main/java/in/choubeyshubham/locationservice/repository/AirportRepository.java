package in.choubeyshubham.locationservice.repository;

import in.choubeyshubham.locationservice.model.Airport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;


public interface AirportRepository extends JpaRepository<Airport, Long> {

    Optional<Airport> findByIataCode(String iataCode);

    List<Airport> findByCityId(Long cityId);

    boolean existsByCityId(Long cityId);
}
