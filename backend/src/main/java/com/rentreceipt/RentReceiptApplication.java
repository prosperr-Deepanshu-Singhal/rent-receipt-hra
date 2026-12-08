package com.rentreceipt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RentReceiptApplication {
    public static void main(String[] args) {
        SpringApplication.run(RentReceiptApplication.class, args);
    }
}
