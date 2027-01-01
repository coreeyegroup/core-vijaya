package in.coreeye.corevijaya;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * core-vijaya modular monolith. Each top-level package below this one is an
 * application module (Spring Modulith); modules talk only through their
 * public API packages. See docs/adr/0001-modular-monolith.md.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CoreVijayaApplication {

    public static void main(String[] args) {
        SpringApplication.run(CoreVijayaApplication.class, args);
    }
}
