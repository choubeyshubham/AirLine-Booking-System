package in.choubeyshubham.ancillaryservice.services;

import in.choubeyshubham.domain.metadata.AncillaryMetadata;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Convert;
import tools.jackson.databind.ObjectMapper;

@Convert
//@Converter
public class AncillaryMetadataConverter implements AttributeConverter<AncillaryMetadata,String> {

    private static final ObjectMapper objectMapper = new ObjectMapper();
    @Override
    public String convertToDatabaseColumn(AncillaryMetadata ancillaryMetadata) {

        if(ancillaryMetadata == null)return null;

        return objectMapper.writeValueAsString(ancillaryMetadata);
    }

    @Override
    public AncillaryMetadata convertToEntityAttribute(String s) {
        if(s == null)return null;
        return objectMapper.readValue(s,AncillaryMetadata.class);
    }
}
