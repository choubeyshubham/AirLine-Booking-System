package in.choubeyshubham.locationservice.controller;

import in.choubeyshubham.exception.AirportException;
import in.choubeyshubham.exception.OperationNotPermittedException;
import in.choubeyshubham.locationservice.exception.GlobalExceptionHandler;
import in.choubeyshubham.locationservice.service.AirportService;
import in.choubeyshubham.locationservice.service.CityService;
import in.choubeyshubham.payload.response.AirportResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LocationControllersTest {

    private boolean returnEmptyBulk;
    private MockMvc airportMvc;
    private MockMvc cityMvc;

    @BeforeEach
    void setUp() {
        AirportService airportService = (AirportService) Proxy.newProxyInstance(
                AirportService.class.getClassLoader(),
                new Class<?>[]{AirportService.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAirportById" -> throw new AirportException("Airport not found with id: " + args[0]);
                    case "createBulkAirports" -> returnEmptyBulk
                            ? List.of()
                            : List.of(AirportResponse.builder().id(1L).iataCode("DEL").build());
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        CityService cityService = (CityService) Proxy.newProxyInstance(
                CityService.class.getClassLoader(),
                new Class<?>[]{CityService.class},
                (proxy, method, args) -> {
                    if ("deleteCity".equals(method.getName())) {
                        throw new OperationNotPermittedException(
                                "Cannot delete city with id " + args[0] + " because airports reference it");
                    }
                    throw new UnsupportedOperationException(method.getName());
                });

        airportMvc = MockMvcBuilders.standaloneSetup(new AirportController(airportService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        cityMvc = MockMvcBuilders.standaloneSetup(new CityController(cityService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getAirportById_notFound_returns404() throws Exception {
        airportMvc.perform(get("/api/airports/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void createBulkAirports_emptyResult_returns200() throws Exception {
        returnEmptyBulk = true;
        airportMvc.perform(post("/api/airports/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isOk());
    }

    @Test
    void createBulkAirports_createdItems_returns201() throws Exception {
        returnEmptyBulk = false;
        airportMvc.perform(post("/api/airports/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"iataCode\":\"DEL\",\"name\":\"IGI\",\"cityId\":1}]"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].iataCode").value("DEL"));
    }

    @Test
    void getAllCities_invalidSortField_returns400() throws Exception {
        cityMvc.perform(get("/api/cities").param("sortBy", "nonExistent"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void deleteCity_referencedByAirports_returns409() throws Exception {
        cityMvc.perform(delete("/api/cities/5"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}
