package in.choubeyshubham.locationservice.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.ZoneId;


@Entity
@Table(name = "cities", indexes = {
        @Index(name = "idx_city_code", columnList = "cityCode"),
        @Index(name = "idx_city_name", columnList = "name"),
        @Index(name = "idx_country_code", columnList = "countryCode")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class City {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 10)
    private String cityCode;

    @Column(nullable = false, length = 5)
    private String countryCode;

    @Column(nullable = false, length = 100)
    private String countryName;

    @Column(length = 10)
    private String regionCode;

    @Column(name = "time_zone_id", length = 50)
    private String timeZoneId;

    @Transient
    @com.fasterxml.jackson.annotation.JsonIgnore
    public ZoneId getTimeZone() {
        return timeZoneId != null ? ZoneId.of(timeZoneId) : null;
    }

    public void setTimeZone(ZoneId zoneId) {
        this.timeZoneId = zoneId != null ? zoneId.getId() : null;
    }

    @Transient
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getCurrentUtcOffset() {
        if (timeZoneId != null) {
            ZoneId zone = ZoneId.of(timeZoneId);
            return zone.getRules().getOffset(Instant.now()).toString();
        }
        return null;
    }

    @Transient
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getStandardUtcOffset() {
        if (timeZoneId != null) {
            ZoneId zone = ZoneId.of(timeZoneId);
            return zone.getRules().getStandardOffset(Instant.now()).toString();
        }
        return null;
    }

    @Transient
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean observesDaylightSaving() {
        if (timeZoneId != null) {
            ZoneId zone = ZoneId.of(timeZoneId);
            return !zone.getRules().getTransitionRules().isEmpty();
        }
        return false;
    }
}
