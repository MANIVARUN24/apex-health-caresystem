package com.apexcare.eureka;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class EurekaServerApplicationTest {

    @Test
    @DisplayName("Eureka Discovery Server context loads successfully")
    void contextLoads() {
        assertTrue(true);
    }
}
