package in.choubeyshubham.ancillaryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
@EnableFeignClients
public class AncillaryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AncillaryServiceApplication.class, args);
    }

}
