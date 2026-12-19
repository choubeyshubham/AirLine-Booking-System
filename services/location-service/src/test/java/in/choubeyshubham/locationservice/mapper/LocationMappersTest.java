package in.choubeyshubham.locationservice.mapper;

import in.choubeyshubham.locationservice.model.Airport;
import in.choubeyshubham.locationservice.model.City;
import in.choubeyshubham.payload.request.AirportRequest;
import in.choubeyshubham.payload.request.CityRequest;
import in.choubeyshubham.payload.response.CityResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocationMappersTest {

    @Test
    void cityMapper_mapsAndNormalizesTimeZoneOffsetAcrossCreateUpdateResponse() {
        CityRequest createReq = CityRequest.builder()
                .name("  New Delhi  ")
                .cityCode(" del ")
                .countryCode(" in ")
                .countryName(" India ")
                .regionCode(" dl ")
                .timeZoneOffset(" +05:30 ")
                .build();

        City entity = CityMapper.toEntity(createReq);
        assertEquals("New Delhi", entity.getName());
        assertEquals("DEL", entity.getCityCode());
        assertEquals("IN", entity.getCountryCode());
        assertEquals("India", entity.getCountryName());
        assertEquals("DL", entity.getRegionCode());
        assertEquals("+05:30", entity.getTimeZoneId());

        CityResponse response = CityMapper.toResponse(entity);
        assertEquals("+05:30", response.getTimeZoneOffset());

        CityRequest updateReq = CityRequest.builder()
                .name("Mumbai")
                .cityCode(" bom ")
                .countryCode(" in ")
                .countryName("India")
                .timeZoneOffset("Z")
                .build();

        CityMapper.updateEntity(entity, updateReq);
        assertEquals("BOM", entity.getCityCode());
        assertEquals("Z", entity.getTimeZoneId());
        assertEquals("Z", CityMapper.toResponse(entity).getTimeZoneOffset());

        CityRequest blankOffsetReq = CityRequest.builder().timeZoneOffset("   ").build();
        CityMapper.updateEntity(entity, blankOffsetReq);
        assertNull(entity.getTimeZoneId());
    }

    @Test
    void airportMapper_normalizesIataCodeAndName() {
        AirportRequest req = AirportRequest.builder()
                .iataCode(" del ")
                .name("  IGI Airport  ")
                .build();

        Airport entity = AirportMapper.toEntity(req);
        assertEquals("DEL", entity.getIataCode());
        assertEquals("IGI Airport", entity.getName());

        AirportRequest updateReq = AirportRequest.builder()
                .iataCode(" bom ")
                .name("  CSMIA  ")
                .build();

        AirportMapper.updateEntity(updateReq, entity);
        assertEquals("BOM", entity.getIataCode());
        assertEquals("CSMIA", entity.getName());
    }

    @Test
    void airportDetailedName_handlesNullName() {
        Airport airport = new Airport();
        assertNull(airport.getDetailedName());
    }
}
