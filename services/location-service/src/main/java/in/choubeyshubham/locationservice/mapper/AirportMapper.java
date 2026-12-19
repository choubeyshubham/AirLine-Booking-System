package in.choubeyshubham.locationservice.mapper;

import in.choubeyshubham.locationservice.model.Airport;
import in.choubeyshubham.payload.request.AirportRequest;
import in.choubeyshubham.payload.response.AirportResponse;

public class AirportMapper {

    public static Airport toEntity(AirportRequest request) {
        if (request == null) return null;

        return Airport.builder()
                .iataCode(normalizeCode(request.getIataCode()))
                .name(trimToNull(request.getName()))
                .timeZoneId(request.getTimeZone() != null ? request.getTimeZone().getId() : null)
                .address(request.getAddress())
                .geoCode(request.getGeoCode())
                .build();
    }

    public static AirportResponse toResponse(Airport airport) {
        if (airport == null) return null;

        return AirportResponse.builder()
                .id(airport.getId())
                .iataCode(airport.getIataCode())
                .name(airport.getName())
                .detailedName(airport.getDetailedName())
                .timeZone(airport.getTimeZone())
                .address(airport.getAddress())
                .city(CityMapper.toResponse(airport.getCity()))
                .geoCode(airport.getGeoCode())
                .analytics(airport.getAnalytics())
                .build();
    }

    public static void updateEntity(AirportRequest request, Airport existingAirport) {
        if (request == null || existingAirport == null) return;

        if (request.getIataCode() != null) {
            existingAirport.setIataCode(normalizeCode(request.getIataCode()));
        }
        if (request.getName() != null) {
            existingAirport.setName(trimToNull(request.getName()));
        }
        if (request.getTimeZone() != null) {
            existingAirport.setTimeZone(request.getTimeZone());
        }
        if (request.getAddress() != null) {
            existingAirport.setAddress(request.getAddress());
        }
        if (request.getGeoCode() != null) {
            existingAirport.setGeoCode(request.getGeoCode());
        }
    }

    private static String normalizeCode(String value) {
        return value != null ? value.trim().toUpperCase() : null;
    }

    private static String trimToNull(String value) {
        return value != null ? value.trim() : null;
    }
}
