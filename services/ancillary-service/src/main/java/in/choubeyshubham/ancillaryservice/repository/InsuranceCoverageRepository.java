package in.choubeyshubham.ancillaryservice.repository;


import in.choubeyshubham.ancillaryservice.model.Ancillary;
import in.choubeyshubham.ancillaryservice.model.InsuranceCoverage;
import in.choubeyshubham.enums.CoverageType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InsuranceCoverageRepository extends JpaRepository<InsuranceCoverage, Long> {

    List<InsuranceCoverage> findByAncillary(Ancillary ancillary);

    List<InsuranceCoverage> findByAncillaryAndActiveTrue(Ancillary ancillary);

    List<InsuranceCoverage> findByCoverageType(CoverageType coverageType);

    List<InsuranceCoverage> findByAncillaryIdAndActiveTrue(Long ancillaryId);
}
