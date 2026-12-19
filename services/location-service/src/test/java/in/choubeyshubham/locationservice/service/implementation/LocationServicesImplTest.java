package in.choubeyshubham.locationservice.service.implementation;

import in.choubeyshubham.exception.AirportException;
import in.choubeyshubham.exception.OperationNotPermittedException;
import in.choubeyshubham.locationservice.model.Airport;
import in.choubeyshubham.locationservice.model.City;
import in.choubeyshubham.locationservice.repository.AirportRepository;
import in.choubeyshubham.locationservice.repository.CityRepository;
import in.choubeyshubham.payload.request.AirportRequest;
import in.choubeyshubham.payload.request.CityRequest;
import in.choubeyshubham.payload.response.AirportResponse;
import in.choubeyshubham.payload.response.CityResponse;
import org.junit.jupiter.api.Test;
import org.springframework.cache.annotation.Caching;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class LocationServicesImplTest {

    private AirportRepository airportRepo(
            java.util.function.Function<Long, Optional<Airport>> findById,
            java.util.function.Function<String, Optional<Airport>> findByIata,
            java.util.function.Function<Long, Boolean> existsByCityId,
            java.util.function.Function<Airport, Airport> save) {
        return (AirportRepository) Proxy.newProxyInstance(
                AirportRepository.class.getClassLoader(),
                new Class<?>[]{AirportRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> findById.apply((Long) args[0]);
                    case "findByIataCode" -> findByIata.apply((String) args[0]);
                    case "existsByCityId" -> existsByCityId.apply((Long) args[0]);
                    case "save" -> save.apply((Airport) args[0]);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private CityRepository cityRepo(
            java.util.function.Function<Long, Optional<City>> findById,
            java.util.function.Function<String, Boolean> existsByCityCode,
            java.util.function.Function<City, City> save) {
        return (CityRepository) Proxy.newProxyInstance(
                CityRepository.class.getClassLoader(),
                new Class<?>[]{CityRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> findById.apply((Long) args[0]);
                    case "existsByCityCode" -> existsByCityCode.apply((String) args[0]);
                    case "save" -> save.apply((City) args[0]);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void getAirportById_notFound_throwsAirportException() {
        AirportServiceImpl service = new AirportServiceImpl(
                airportRepo(id -> Optional.empty(), code -> Optional.empty(), cid -> false, a -> a),
                cityRepo(id -> Optional.empty(), code -> false, c -> c));

        assertThrows(AirportException.class, () -> service.getAirportById(99L));
    }

    @Test
    void createAirport_normalizesIataAndChecksDuplicate() throws Exception {
        AtomicReference<String> queriedIata = new AtomicReference<>();
        City city = City.builder().id(1L).name("Delhi").cityCode("DEL").countryCode("IN").countryName("India").build();
        AirportServiceImpl service = new AirportServiceImpl(
                airportRepo(
                        id -> Optional.empty(),
                        code -> {
                            queriedIata.set(code);
                            return Optional.empty();
                        },
                        cid -> false,
                        a -> a),
                cityRepo(id -> Optional.of(city), code -> false, c -> c));

        AirportRequest request = AirportRequest.builder()
                .iataCode(" del ")
                .name("IGI")
                .cityId(1L)
                .build();

        AirportResponse response = service.createAirport(request);
        assertEquals("DEL", response.getIataCode());
        assertEquals("DEL", queriedIata.get());
    }

    @Test
    void createBulkAirports_skipsNullCityId() {
        AtomicInteger cityLookups = new AtomicInteger();
        AirportServiceImpl service = new AirportServiceImpl(
                airportRepo(id -> Optional.empty(), code -> Optional.empty(), cid -> false, a -> a),
                cityRepo(id -> {
                    cityLookups.incrementAndGet();
                    return Optional.empty();
                }, code -> false, c -> c));

        AirportRequest request = AirportRequest.builder()
                .iataCode("DEL")
                .name("IGI")
                .cityId(null)
                .build();

        List<AirportResponse> created = service.createBulkAirports(List.of(request));
        assertTrue(created.isEmpty());
        assertEquals(0, cityLookups.get());
    }

    @Test
    void createCity_acceptsNormalizedLowercaseAndZOffset() throws Exception {
        AtomicReference<String> checkedCode = new AtomicReference<>();
        CityServiceImpl service = new CityServiceImpl(
                cityRepo(
                        id -> Optional.empty(),
                        code -> {
                            checkedCode.set(code);
                            return false;
                        },
                        c -> c),
                airportRepo(id -> Optional.empty(), code -> Optional.empty(), cid -> false, a -> a));

        CityRequest request = CityRequest.builder()
                .name("London")
                .cityCode(" lon ")
                .countryCode(" gb ")
                .countryName("United Kingdom")
                .timeZoneOffset("Z")
                .build();

        CityResponse response = service.createCity(request);
        assertEquals("LON", checkedCode.get());
        assertEquals("LON", response.getCityCode());
        assertEquals("GB", response.getCountryCode());
        assertEquals("Z", response.getTimeZoneOffset());
    }

    @Test
    void createCity_rejectsInvalidUtcOffset() {
        AtomicBoolean saved = new AtomicBoolean();
        CityServiceImpl service = new CityServiceImpl(
                cityRepo(id -> Optional.empty(), code -> false, c -> {
                    saved.set(true);
                    return c;
                }),
                airportRepo(id -> Optional.empty(), code -> Optional.empty(), cid -> false, a -> a));

        CityRequest request = CityRequest.builder()
                .name("Bad City")
                .cityCode("BAD")
                .countryCode("IN")
                .countryName("India")
                .timeZoneOffset("+99:99")
                .build();

        assertThrows(IllegalArgumentException.class, () -> service.createCity(request));
        assertFalse(saved.get());
    }

    @Test
    void deleteCity_referencedByAirport_throwsOperationNotPermitted() {
        City city = City.builder().id(5L).name("Delhi").cityCode("DEL").countryCode("IN").countryName("India").build();
        CityServiceImpl service = new CityServiceImpl(
                cityRepo(id -> Optional.of(city), code -> false, c -> c),
                airportRepo(id -> Optional.empty(), code -> Optional.empty(), cid -> cid == 5L, a -> a));

        assertThrows(OperationNotPermittedException.class, () -> service.deleteCity(5L));
    }

    @Test
    void cacheEvictionAnnotations_coverRequiredCaches() throws Exception {
        assertEquals(Set.of("allAirports", "airportsByCity"),
                evictedCaches(AirportServiceImpl.class.getMethod("createAirport", AirportRequest.class)));
        assertEquals(Set.of("allAirports", "airportsByCity"),
                evictedCaches(AirportServiceImpl.class.getMethod("createBulkAirports", List.class)));
        assertEquals(Set.of("airports", "allAirports", "airportsByCity"),
                evictedCaches(AirportServiceImpl.class.getMethod("updateAirport", Long.class, AirportRequest.class)));
        assertEquals(Set.of("airports", "allAirports", "airportsByCity"),
                evictedCaches(AirportServiceImpl.class.getMethod("deleteAirport", Long.class)));

        assertEquals(Set.of("cities", "airports", "allAirports", "airportsByCity"),
                evictedCaches(CityServiceImpl.class.getMethod("updateCity", Long.class, CityRequest.class)));
        assertEquals(Set.of("cities", "airports", "allAirports", "airportsByCity"),
                evictedCaches(CityServiceImpl.class.getMethod("deleteCity", Long.class)));
    }

    private Set<String> evictedCaches(Method method) {
        Caching caching = method.getAnnotation(Caching.class);
        assertNotNull(caching, "Expected @Caching on " + method.getName());
        return Arrays.stream(caching.evict())
                .flatMap(e -> Arrays.stream(e.cacheNames()))
                .collect(Collectors.toSet());
    }
}
