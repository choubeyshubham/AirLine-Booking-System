package in.choubeyshubham.ancillaryservice.mapper;

import in.choubeyshubham.ancillaryservice.model.Ancillary;
import in.choubeyshubham.payload.response.AncillaryResponse;
import in.choubeyshubham.payload.response.InsuranceCoverageResponse;

import java.util.List;




public class AncillaryMapper {

    public static AncillaryResponse toResponse(
            Ancillary entity,
            List<InsuranceCoverageResponse> coverageResponseList) {
        if (entity == null) {
            return null;
        }

        return AncillaryResponse.builder()
                .id(entity.getId())
                .type(entity.getType())
                .subType(entity.getSubType())
                .rfisc(entity.getRfisc())
                .name(entity.getName())
                .description(entity.getDescription())
                .metadata(entity.getMetadata())
                .coverages(coverageResponseList)
                .displayOrder(entity.getDisplayOrder())
                .airlineId(entity.getAirlineId())
                .build();
    }
}
