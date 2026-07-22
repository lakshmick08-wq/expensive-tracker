package com.expense.tracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ExpenseTrackerApplication — Spring Boot entry point.
 *
 * Starts the embedded Tomcat server on port 8080.
 * REST API is available at: http://localhost:8080/api/
 */
@SpringBootApplication
public class ExpenseTrackerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExpenseTrackerApplication.class, args);
    }
}
