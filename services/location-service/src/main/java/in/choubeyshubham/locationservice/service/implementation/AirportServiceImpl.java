package in.choubeyshubham.locationservice.service.implementation;


import in.choubeyshubham.exception.AirportException;
import in.choubeyshubham.exception.CityException;
import in.choubeyshubham.locationservice.mapper.AirportMapper;
import in.choubeyshubham.locationservice.model.Airport;
import in.choubeyshubham.locationservice.model.City;
import in.choubeyshubham.locationservice.repository.AirportRepository;
import in.choubeyshubham.locationservice.repository.CityRepository;
import in.choubeyshubham.locationservice.service.AirportService;
import in.choubeyshubham.payload.request.AirportRequest;
import in.choubeyshubham.payload.response.AirportResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AirportServiceImpl implements AirportService {

    private final AirportRepository airportRepository;
    private final CityRepository cityRepository;

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = "allAirports", allEntries = true),
            @CacheEvict(cacheNames = "airportsByCity", allEntries = true)
    })
    public AirportResponse createAirport(AirportRequest request) throws AirportException, CityException {
        String iataCode = normalizeCode(request.getIataCode());
        if (airportRepository.findByIataCode(iataCode).isPresent()) {
            throw new AirportException("Airport with IATA code " + iataCode + " already exists.");
        }

        City city = cityRepository.findById(request.getCityId())
                .orElseThrow(() -> new CityException("City not found with id: " + request.getCityId()));

        Airport airport = AirportMapper.toEntity(request);
        airport.setCity(city);

        Airport savedAirport = airportRepository.save(airport);
        return AirportMapper.toResponse(savedAirport);
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = "allAirports", allEntries = true),
            @CacheEvict(cacheNames = "airportsByCity", allEntries = true)
    })
    public List<AirportResponse> createBulkAirports(List<AirportRequest> requests) {
        List<AirportResponse> createdAirports = new ArrayList<>();
        List<String> skippedCodes = new ArrayList<>();

        for (AirportRequest request : requests) {
            String iataCode = normalizeCode(request.getIataCode());
            if (iataCode == null || iataCode.isBlank()) {
                skippedCodes.add("null/blank (invalid IATA code)");
                continue;
            }
            if (airportRepository.findByIataCode(iataCode).isPresent()) {
                skippedCodes.add(iataCode + " (already exists)");
                continue;
            }

            if (request.getCityId() == null) {
                skippedCodes.add(iataCode + " (cityId is missing)");
                continue;
            }

            Optional<City> cityOpt = cityRepository.findById(request.getCityId());
            if (cityOpt.isEmpty()) {
                skippedCodes.add(iataCode + " (city not found with id: " + request.getCityId() + ")");
                continue;
            }

            Airport airport = AirportMapper.toEntity(request);
            airport.setCity(cityOpt.get());

            Airport savedAirport = airportRepository.save(airport);
            createdAirports.add(AirportMapper.toResponse(savedAirport));
        }

        if (!skippedCodes.isEmpty()) {
            log.info("Bulk airport creation - skipped: {}", skippedCodes);
        }
        log.info("Bulk airport creation - created {} out of {} airports", createdAirports.size(), requests.size());

        return createdAirports;
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "airports", key = "#id")
    public AirportResponse getAirportById(Long id) throws AirportException {
        Airport airport = airportRepository.findById(id)
                .orElseThrow(() -> new AirportException("Airport not found with id: " + id));
        return AirportMapper.toResponse(airport);
    }


    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "allAirports")
    public List<AirportResponse> getAllAirports() {
        return airportRepository.findAll().stream()
                .map(AirportMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = "airports", key = "#id"),
            @CacheEvict(cacheNames = "allAirports", allEntries = true),
            @CacheEvict(cacheNames = "airportsByCity", allEntries = true)
    })
    public AirportResponse updateAirport(Long id, AirportRequest request) throws AirportException, CityException {
        Airport existingAirport = airportRepository.findById(id)
                .orElseThrow(() -> new AirportException("Airport not found with id: " + id));

        String iataCode = normalizeCode(request.getIataCode());
        if (iataCode != null
                && !existingAirport.getIataCode().equals(iataCode)
                && airportRepository.findByIataCode(iataCode).isPresent()) {
            throw new AirportException("IATA code " + iataCode + " is already taken.");
        }

        if (request.getCityId() != null) {
            City newCity = cityRepository.findById(request.getCityId())
                    .orElseThrow(() -> new CityException("City not found with id: " + request.getCityId()));
            existingAirport.setCity(newCity);
        }

        AirportMapper.updateEntity(request, existingAirport);

        Airport updatedAirport = airportRepository.save(existingAirport);
        return AirportMapper.toResponse(updatedAirport);
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = "airports", key = "#id"),
            @CacheEvict(cacheNames = "allAirports", allEntries = true),
            @CacheEvict(cacheNames = "airportsByCity", allEntries = true)
    })
    public void deleteAirport(Long id) throws AirportException {
        Airport airport = airportRepository.findById(id)
                .orElseThrow(() -> new AirportException("Airport not found with id: " + id));
        airportRepository.delete(airport);
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "airportsByCity", key = "#cityId")
    public List<AirportResponse> getAirportsByCityId(Long cityId) {
        return airportRepository.findByCityId(cityId).stream()
                .map(AirportMapper::toResponse)
                .collect(Collectors.toList());
    }

    private String normalizeCode(String value) {
        return value != null ? value.trim().toUpperCase() : null;
    }
}
