package in.choubeyshubham.ancillaryservice.services.impl;


import in.choubeyshubham.ancillaryservice.mapper.FlightMealMapper;
import in.choubeyshubham.ancillaryservice.model.FlightMeal;
import in.choubeyshubham.ancillaryservice.model.Meal;
import in.choubeyshubham.ancillaryservice.repository.FlightMealRepository;
import in.choubeyshubham.ancillaryservice.repository.MealRepository;
import in.choubeyshubham.ancillaryservice.services.FlightMealService;
import in.choubeyshubham.ancillaryservice.specification.FlightMealSpecification;
import in.choubeyshubham.exception.ResourceNotFoundException;
import in.choubeyshubham.payload.request.FlightMealRequest;
import in.choubeyshubham.payload.response.FlightMealResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;



@Service
@RequiredArgsConstructor
@Slf4j
public class FlightMealServiceImpl implements FlightMealService {

    private final FlightMealRepository flightMealRepository;
    private final MealRepository mealRepository;

    @Override
    @Transactional
    public FlightMealResponse create(FlightMealRequest request) throws ResourceNotFoundException {
        log.debug("Creating flight meal for flight ID: {} and meal ID: {}",
                request.getFlightId(), request.getMealId());

        Meal meal = mealRepository.findById(request.getMealId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Meal not found with id: " + request.getMealId()));

        Specification<FlightMeal> spec = FlightMealSpecification.hasFlightIdAndMealId(
                request.getFlightId(), request.getMealId());
        if (flightMealRepository.exists(spec)) {
            throw new IllegalArgumentException("Meal is already assigned to this flight");
        }

        FlightMeal flightMeal = FlightMeal.builder()
                .flightId(request.getFlightId())
                .meal(meal)
                .available(request.getAvailable())
                .price(request.getPrice())
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0)
                .build();

        FlightMeal saved = flightMealRepository.save(flightMeal);
        log.info("Flight meal created successfully with id: {}", saved.getId());
        return FlightMealMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public List<FlightMealResponse> bulkCreate(List<FlightMealRequest> requests)
            throws ResourceNotFoundException {
        log.debug("Bulk creating {} flight meals", requests.size());

        List<FlightMealResponse> responses = new ArrayList<>();

        for (FlightMealRequest request : requests) {
            Meal meal = mealRepository.findById(request.getMealId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Meal not found with id: " + request.getMealId()));

            Specification<FlightMeal> spec = FlightMealSpecification.hasFlightIdAndMealId(
                    request.getFlightId(), request.getMealId());
            if (flightMealRepository.exists(spec)) {
                log.warn("Skipping flight meal - meal {} already assigned to flight {}",
                        request.getMealId(), request.getFlightId());
                continue;
            }

            FlightMeal flightMeal = FlightMeal.builder()
                    .flightId(request.getFlightId())
                    .meal(meal)
                    .available(request.getAvailable())
                    .price(request.getPrice())
                    .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0)
                    .build();

            FlightMeal saved = flightMealRepository.save(flightMeal);
            responses.add(FlightMealMapper.toResponse(saved));
        }

        log.info("Successfully created {} flight meals", responses.size());
        return responses;
    }

    @Override
    @Transactional(readOnly = true)
    public FlightMealResponse getById(Long id) throws ResourceNotFoundException {
        FlightMeal flightMeal = flightMealRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FlightMeal not found with id: " + id));
        return FlightMealMapper.toResponse(flightMeal);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FlightMealResponse> getByFlightId(Long flightId) {
        Specification<FlightMeal> spec = FlightMealSpecification.hasFlightId(flightId);
        return flightMealRepository.findAll(spec).stream()
                .map(FlightMealMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<FlightMealResponse> getAllByIds(List<Long> Ids) {
        List<FlightMeal> meals = flightMealRepository.findAllById(Ids);
        return meals.stream().map(
                FlightMealMapper::toResponse
        ).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public FlightMealResponse update(Long id, FlightMealRequest request) throws ResourceNotFoundException {
        log.debug("Updating flight meal with id: {}", id);

        FlightMeal flightMeal = flightMealRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FlightMeal not found with id: " + id));

        // Update flight ID if changed
        if (!flightMeal.getFlightId().equals(request.getFlightId())) {
            flightMeal.setFlightId(request.getFlightId());
        }

        // Update meal if changed
        if (!flightMeal.getMeal().getId().equals(request.getMealId())) {
            Meal meal = mealRepository.findById(request.getMealId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Meal not found with id: " + request.getMealId()));
            flightMeal.setMeal(meal);
        }

        flightMeal.setAvailable(request.getAvailable());
        flightMeal.setPrice(request.getPrice());
        flightMeal.setDisplayOrder(request.getDisplayOrder());

        FlightMeal updated = flightMealRepository.save(flightMeal);
        log.info("Flight meal updated successfully with id: {}", updated.getId());
        return FlightMealMapper.toResponse(updated);
    }

    @Override
    @Transactional
    public void delete(Long id) throws ResourceNotFoundException {
        if (!flightMealRepository.existsById(id)) {
            throw new ResourceNotFoundException("FlightMeal not found with id: " + id);
        }
        flightMealRepository.deleteById(id);
        log.info("Flight meal deleted successfully with id: {}", id);
    }

    @Override
    @Transactional
    public FlightMealResponse updateAvailability(Long id, Boolean available) throws ResourceNotFoundException {
        FlightMeal flightMeal = flightMealRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FlightMeal not found with id: " + id));
        flightMeal.setAvailable(available);
        FlightMeal updated = flightMealRepository.save(flightMeal);
        log.info("Flight meal availability updated successfully for id: {}", updated.getId());
        return FlightMealMapper.toResponse(updated);
    }

    @Override
    public Double calculateMealPrice(List<Long> mealIds) {
        List<FlightMeal> meals=flightMealRepository.findAllById(mealIds);
        double total=0.0;
        for(FlightMeal flightMeal : meals) {
            total+=flightMeal.getPrice();
        }
        return total;
    }


}
