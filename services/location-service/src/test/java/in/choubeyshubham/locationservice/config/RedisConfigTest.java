package in.choubeyshubham.locationservice.config;

import in.choubeyshubham.embeddable.Address;
import in.choubeyshubham.embeddable.Analytics;
import in.choubeyshubham.embeddable.GeoCode;
import in.choubeyshubham.payload.response.AirportResponse;
import in.choubeyshubham.payload.response.CityResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RedisConfigTest {

    private RedisConnectionFactory stubFactory() {
        return (RedisConnectionFactory) Proxy.newProxyInstance(
                RedisConnectionFactory.class.getClassLoader(),
                new Class<?>[]{RedisConnectionFactory.class},
                (proxy, method, args) -> null
        );
    }

    @Test
    void cacheManager_configuresExpectedCachesWithoutUnusedEntries() {
        RedisConfig config = new RedisConfig();
        RedisCacheManager manager = config.cacheManager(stubFactory());
        manager.afterPropertiesSet();

        Map<String, RedisCacheConfiguration> configs = manager.getCacheConfigurations();
        assertTrue(configs.containsKey("airports"));
        assertTrue(configs.containsKey("airportsByCity"));
        assertTrue(configs.containsKey("allAirports"));
        assertTrue(configs.containsKey("cities"));
        assertFalse(configs.containsKey("airportsByIata"));
        assertFalse(configs.containsKey("citiesByCode"));
    }

    @Test
    void jsonSerializer_roundTripsAirportResponseWithZoneIdAndNestedCity() {
        RedisConfig config = new RedisConfig();
        RedisCacheManager manager = config.cacheManager(stubFactory());
        manager.afterPropertiesSet();
        RedisCacheConfiguration airportCfg = manager.getCacheConfigurations().get("airports");

        @SuppressWarnings("unchecked")
        RedisSerializationContext.SerializationPair<Object> valuePair =
                (RedisSerializationContext.SerializationPair<Object>) airportCfg.getValueSerializationPair();

        AirportResponse original = AirportResponse.builder()
                .id(1L)
                .iataCode("DEL")
                .name("Indira Gandhi International Airport")
                .detailedName("INDIRA GANDHI INTERNATIONAL AIRPORT/IN")
                .timeZone(ZoneId.of("Asia/Kolkata"))
                .address(Address.builder().street("Airport Rd").postalCode("110037").build())
                .city(CityResponse.builder()
                        .id(10L)
                        .name("New Delhi")
                        .cityCode("DEL")
                        .countryCode("IN")
                        .countryName("India")
                        .regionCode("DL")
                        .timeZoneOffset("+05:30")
                        .build())
                .geoCode(GeoCode.builder().latitude(28.5562).longitude(77.1000).build())
                .analytics(Analytics.builder().travelerScore(90).build())
                .build();

        ByteBuffer bytes = valuePair.write(original);
        Object restoredObj = valuePair.read(bytes);

        assertInstanceOf(AirportResponse.class, restoredObj);
        AirportResponse restored = (AirportResponse) restoredObj;
        assertEquals("DEL", restored.getIataCode());
        assertEquals(ZoneId.of("Asia/Kolkata"), restored.getTimeZone());
        assertEquals("+05:30", restored.getCity().getTimeZoneOffset());

        AirportResponse offsetAirport = AirportResponse.builder()
                .id(2L)
                .iataCode("UTC")
                .name("Offset Test Airport")
                .timeZone(ZoneId.of("+05:30"))
                .build();

        ByteBuffer offsetBytes = valuePair.write(offsetAirport);
        AirportResponse restoredOffset = (AirportResponse) valuePair.read(offsetBytes);
        assertEquals(ZoneId.of("+05:30"), restoredOffset.getTimeZone());

        List<AirportResponse> list = new ArrayList<>(List.of(original));
        ByteBuffer listBytes = valuePair.write(list);
        @SuppressWarnings("unchecked")
        List<AirportResponse> restoredList = (List<AirportResponse>) valuePair.read(listBytes);
        assertEquals(1, restoredList.size());
        assertEquals("DEL", restoredList.get(0).getIataCode());
    }
}
