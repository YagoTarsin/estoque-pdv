package br.com.masmorra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MasmorraApplication {

    public static void main(String[] args) {
        SpringApplication.run(MasmorraApplication.class, args);
    }
}
