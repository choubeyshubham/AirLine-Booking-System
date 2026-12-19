package in.choubeyshubham.locationservice.mapper;


import in.choubeyshubham.locationservice.model.City;
import in.choubeyshubham.payload.request.CityRequest;
import in.choubeyshubham.payload.response.CityResponse;

public class CityMapper {

    public static City toEntity(CityRequest request) {
        if (request == null) return null;

        return City.builder()
                .name(trimToNull(request.getName()))
                .cityCode(normalizeCode(request.getCityCode()))
                .countryCode(normalizeCode(request.getCountryCode()))
                .countryName(trimToNull(request.getCountryName()))
                .regionCode(normalizeCode(request.getRegionCode()))
                .timeZoneId(trimToNull(request.getTimeZoneOffset()))
                .build();
    }

    public static CityResponse toResponse(City city) {
        if (city == null) return null;

        return CityResponse.builder()
                .id(city.getId())
                .name(city.getName())
                .cityCode(city.getCityCode())
                .countryCode(city.getCountryCode())
                .countryName(city.getCountryName())
                .regionCode(city.getRegionCode())
                .timeZoneOffset(city.getTimeZoneId())
                .build();
    }

    public static City updateEntity(City city, CityRequest request) {
        if (request.getName() != null) {
            city.setName(request.getName().trim());
        }
        if (request.getCityCode() != null) {
            city.setCityCode(normalizeCode(request.getCityCode()));
        }
        if (request.getCountryCode() != null) {
            city.setCountryCode(normalizeCode(request.getCountryCode()));
        }
        if (request.getCountryName() != null) {
            city.setCountryName(request.getCountryName().trim());
        }
        if (request.getRegionCode() != null) {
            city.setRegionCode(normalizeCode(request.getRegionCode()));
        }
        if (request.getTimeZoneOffset() != null) {
            city.setTimeZoneId(trimToNull(request.getTimeZoneOffset()));
        }
        return city;
    }

    private static String normalizeCode(String value) {
        return value != null ? value.trim().toUpperCase() : null;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
