package in.choubeyshubham.subscriptionservice.mapper;

import in.choubeyshubham.subscriptionservice.dto.ClientConfigRequest;
import in.choubeyshubham.subscriptionservice.dto.ClientConfigResponse;
import in.choubeyshubham.subscriptionservice.model.ClientConfig;

public final class ClientConfigMapper {

    private ClientConfigMapper() {
    }

    public static ClientConfig toEntity(ClientConfigRequest request) {
        if (request == null) return null;
        return ClientConfig.builder()
                .airlineId(request.getAirlineId())
                .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                .defaultCurrency(request.getDefaultCurrency() != null ? request.getDefaultCurrency() : "USD")
                .trialDays(request.getTrialDays() != null ? request.getTrialDays() : 0)
                .gracePeriodDays(request.getGracePeriodDays() != null ? request.getGracePeriodDays() : 7)
                .allowPlanChanges(request.getAllowPlanChanges() != null ? request.getAllowPlanChanges() : true)
                .build();
    }

    public static ClientConfigResponse toResponse(ClientConfig config) {
        if (config == null) return null;
        return ClientConfigResponse.builder()
                .id(config.getId())
                .airlineId(config.getAirlineId())
                .enabled(config.getEnabled())
                .defaultCurrency(config.getDefaultCurrency())
                .trialDays(config.getTrialDays())
                .gracePeriodDays(config.getGracePeriodDays())
                .allowPlanChanges(config.getAllowPlanChanges())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }

    /** Applies only the non-null fields of the request; airlineId is immutable and never changed here. */
    public static void updateEntity(ClientConfigRequest request, ClientConfig existing) {
        if (request == null || existing == null) return;
        if (request.getEnabled() != null) existing.setEnabled(request.getEnabled());
        if (request.getDefaultCurrency() != null) existing.setDefaultCurrency(request.getDefaultCurrency());
        if (request.getTrialDays() != null) existing.setTrialDays(request.getTrialDays());
        if (request.getGracePeriodDays() != null) existing.setGracePeriodDays(request.getGracePeriodDays());
        if (request.getAllowPlanChanges() != null) existing.setAllowPlanChanges(request.getAllowPlanChanges());
    }
}
