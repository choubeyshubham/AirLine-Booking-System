package in.choubeyshubham.subscriptionservice.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Per-airline (client) subscription configuration. Each airline that sells
 * subscriptions owns exactly one ClientConfig, which controls whether the
 * subscription program is live for that airline and the defaults applied to
 * its subscribers (currency, trial length, grace period, plan-change policy).
 */
@Entity
@Table(name = "client_configs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
public class ClientConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Cross-service ref: Airline (owned by airline-core-service)
    @Column(name = "airline_id", nullable = false, unique = true)
    private Long airlineId;

    @Builder.Default
    @Column(nullable = false)
    private Boolean enabled = true;

    @Column(name = "default_currency", nullable = false, length = 3)
    private String defaultCurrency;

    @Builder.Default
    @Column(name = "trial_days", nullable = false)
    private Integer trialDays = 0;

    @Builder.Default
    @Column(name = "grace_period_days", nullable = false)
    private Integer gracePeriodDays = 7;

    @Builder.Default
    @Column(name = "allow_plan_changes", nullable = false)
    private Boolean allowPlanChanges = true;

    // Audit
    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void preCreate() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }
}
