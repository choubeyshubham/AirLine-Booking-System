package in.choubeyshubham.locationservice.service.implementation;


import in.choubeyshubham.exception.OperationNotPermittedException;
import in.choubeyshubham.exception.ResourceNotFoundException;
import in.choubeyshubham.locationservice.mapper.CityMapper;
import in.choubeyshubham.locationservice.model.City;
import in.choubeyshubham.locationservice.repository.AirportRepository;
import in.choubeyshubham.locationservice.repository.CityRepository;
import in.choubeyshubham.locationservice.service.CityService;
import in.choubeyshubham.payload.request.CityRequest;
import in.choubeyshubham.payload.response.CityResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CityServiceImpl implements CityService {

    private final CityRepository cityRepository;
    private final AirportRepository airportRepository;

    // ---------- Core CRUD ----------

    @Override
    @Transactional
    public CityResponse createCity(CityRequest request) throws OperationNotPermittedException {
        validateCityRequest(request);

        String cityCode = normalizeCode(request.getCityCode());
        if (cityRepository.existsByCityCode(cityCode)) {
            throw new OperationNotPermittedException("City with code " + cityCode + " already exists");
        }

        City city = CityMapper.toEntity(request);
        City savedCity = cityRepository.save(city);

        log.info("City created: {} ({})", savedCity.getName(), savedCity.getCityCode());
        return CityMapper.toResponse(savedCity);
    }

    @Override
    @Transactional
    public List<CityResponse> createBulkCities(List<CityRequest> requests) {
        List<CityResponse> createdCities = new ArrayList<>();
        List<String> skippedCodes = new ArrayList<>();

        for (CityRequest request : requests) {
            String cityCode = normalizeCode(request.getCityCode());
            try {
                validateCityRequest(request);
            } catch (IllegalArgumentException e) {
                skippedCodes.add(cityCode + " (invalid: " + e.getMessage() + ")");
                continue;
            }

            if (cityRepository.existsByCityCode(cityCode)) {
                skippedCodes.add(cityCode + " (already exists)");
                continue;
            }

            City city = CityMapper.toEntity(request);
            City savedCity = cityRepository.save(city);
            createdCities.add(CityMapper.toResponse(savedCity));
        }

        if (!skippedCodes.isEmpty()) {
            log.info("Bulk city creation - skipped: {}", skippedCodes);
        }
        log.info("Bulk city creation - created {} out of {} cities", createdCities.size(), requests.size());

        return createdCities;
    }

    @Override
    @Cacheable(cacheNames = "cities", key = "#id")
    public CityResponse getCityById(Long id) throws ResourceNotFoundException {
        City city = cityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("City not found with id: " + id));
        return CityMapper.toResponse(city);
    }


    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = "cities", key = "#id"),
            @CacheEvict(cacheNames = "airports", allEntries = true),
            @CacheEvict(cacheNames = "allAirports", allEntries = true),
            @CacheEvict(cacheNames = "airportsByCity", allEntries = true)
    })
    public CityResponse updateCity(Long id, CityRequest request)
            throws ResourceNotFoundException, OperationNotPermittedException {
        City city = cityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("City not found with id: " + id));

        validateCityRequest(request);

        String cityCode = normalizeCode(request.getCityCode());
        if (cityRepository.existsByCityCodeAndIdNot(cityCode, id)) {
            throw new OperationNotPermittedException("City with code " + cityCode + " already exists");
        }

        City updatedCity = cityRepository.save(CityMapper.updateEntity(city, request));

        log.info("City updated: {} ({})", updatedCity.getName(), updatedCity.getCityCode());
        return CityMapper.toResponse(updatedCity);
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = "cities", key = "#id"),
            @CacheEvict(cacheNames = "airports", allEntries = true),
            @CacheEvict(cacheNames = "allAirports", allEntries = true),
            @CacheEvict(cacheNames = "airportsByCity", allEntries = true)
    })
    public void deleteCity(Long id) throws ResourceNotFoundException, OperationNotPermittedException {
        City city = cityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("City not found with id: " + id));
        if (airportRepository.existsByCityId(id)) {
            throw new OperationNotPermittedException(
                    "Cannot delete city with id " + id + " because airports reference it");
        }
        cityRepository.delete(city);
        log.info("City deleted: {} ({})", city.getName(), city.getCityCode());
    }

    @Override
    public Page<CityResponse> getAllCities(Pageable pageable) {
        return cityRepository.findAll(pageable).map(CityMapper::toResponse);
    }

    // ---------- Search & Query ----------

    @Override
    public Page<CityResponse> searchCities(String keyword, Pageable pageable) {
        return cityRepository.searchByKeyword(keyword, pageable)
                .map(CityMapper::toResponse);
    }

    @Override
    public Page<CityResponse> getCitiesByCountryCode(String countryCode, Pageable pageable) {
        return cityRepository.findByCountryCodeIgnoreCase(normalizeCode(countryCode), pageable)
                .map(CityMapper::toResponse);
    }



    // ---------- Validation ----------

    @Override
    public boolean cityExists(String cityCode) {
        String normalized = normalizeCode(cityCode);
        return normalized != null && cityRepository.existsByCityCode(normalized);
    }

    @Override
    public boolean validateCityCode(String cityCode) {
        String normalized = normalizeCode(cityCode);
        return normalized != null && normalized.length() <= 10 && normalized.matches("[A-Z0-9]{2,10}");
    }

    // ---------- Private Helpers ----------

    private void validateCityRequest(CityRequest request) {
        if (!validateCityCode(request.getCityCode())) {
            throw new IllegalArgumentException("Invalid city code format. Must be 2-10 alphanumeric characters.");
        }

        String countryCode = normalizeCode(request.getCountryCode());
        if (countryCode == null || !countryCode.matches("[A-Z]{2,5}")) {
            throw new IllegalArgumentException("Country code must be 2-5 uppercase letters");
        }

        String timeZoneOffset = request.getTimeZoneOffset() != null ? request.getTimeZoneOffset().trim() : null;
        if (timeZoneOffset != null && !timeZoneOffset.isEmpty()) {
            try {
                ZoneOffset.of(timeZoneOffset);
            } catch (DateTimeException e) {
                throw new IllegalArgumentException("Time zone offset must be a valid UTC offset (e.g. Z or ±HH:MM)");
            }
        }
    }

    private String normalizeCode(String value) {
        return value != null ? value.trim().toUpperCase() : null;
    }
}
