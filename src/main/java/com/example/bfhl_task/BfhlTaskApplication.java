package com.example.bfhl_task;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;
import java.util.HashMap;
import java.util.Map;
import java.util.Collections;

@SpringBootApplication
@Slf4j
public class BfhlTaskApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(BfhlTaskApplication.class);
        app.setDefaultProperties(Collections.singletonMap("server.port", "8081")); // Use port 8081 to avoid conflicts
        app.run(args);
    }

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder.build();
    }

    @Bean
    public CommandLineRunner run(RestTemplate restTemplate) {
        return args -> {
            String myName = "Barla Akhil";
            String myRegNo = "22BCE7371";
            String myEmail = "akhil.22bce7371@vitapstudent.ac.in";
            
            // Query 1 (ODD)
            String queryOdd = "SELECT d.DEPARTMENT_NAME, p.AMOUNT AS SALARY, CONCAT(e.FIRST_NAME, ' ', e.LAST_NAME) AS EMPLOYEE_NAME, TIMESTAMPDIFF(YEAR, e.DOB, CURDATE()) AS AGE FROM DEPARTMENT d JOIN EMPLOYEE e ON d.DEPARTMENT_ID = e.DEPARTMENT JOIN PAYMENTS p ON e.EMP_ID = p.EMP_ID WHERE DAY(p.PAYMENT_TIME) <> 1 AND (e.DEPARTMENT, p.AMOUNT) IN (SELECT e2.DEPARTMENT, MAX(p2.AMOUNT) FROM EMPLOYEE e2 JOIN PAYMENTS p2 ON e2.EMP_ID = p2.EMP_ID WHERE DAY(p2.PAYMENT_TIME) <> 1 GROUP BY e2.DEPARTMENT)";

            // Query 2 (EVEN)
            String queryEven = "SELECT d.DEPARTMENT_NAME, AVG(TIMESTAMPDIFF(YEAR, e.DOB, CURDATE())) AS AVERAGE_AGE, SUBSTRING_INDEX(GROUP_CONCAT(CONCAT(e.FIRST_NAME, ' ', e.LAST_NAME) SEPARATOR ', '), ', ', 10) AS EMPLOYEE_LIST FROM DEPARTMENT d JOIN EMPLOYEE e ON d.DEPARTMENT_ID = e.DEPARTMENT JOIN PAYMENTS p ON e.EMP_ID = p.EMP_ID WHERE p.AMOUNT > 70000 GROUP BY d.DEPARTMENT_ID, d.DEPARTMENT_NAME ORDER BY d.DEPARTMENT_ID DESC";

            
            String finalSqlQuery = queryOdd; 
            try {
                String digits = myRegNo.replaceAll("[^0-9]", "");
                if (!digits.isEmpty()) {
                    int lastDigit = Integer.parseInt(digits.substring(digits.length() - 1));
                    if (lastDigit % 2 == 0) {
                        finalSqlQuery = queryEven;
                        log.info("RegNo is EVEN. Using Query 2.");
                    } else {
                        log.info("RegNo is ODD. Using Query 1.");
                    }
                }
            } catch (Exception e) {}

            String generateUrl = "https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA";
            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("name", myName);
            requestBody.put("regNo", myRegNo);
            requestBody.put("email", myEmail);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(requestBody, headers);

            try {
                log.info("Sending initial request...");
                ResponseEntity<String> response = restTemplate.exchange(generateUrl, HttpMethod.POST, entity, String.class);
                
                log.info("SERVER RESPONSE: " + response.getBody());
                
                ObjectMapper mapper = new ObjectMapper();
                JsonNode root = mapper.readTree(response.getBody());
                
                
                String webhookUrl = "";
                if (root.has("webhookUrl")) webhookUrl = root.get("webhookUrl").asText();
                else if (root.has("url")) webhookUrl = root.get("url").asText();
                else if (root.has("webhook")) webhookUrl = root.get("webhook").asText();

                String accessToken = "";
                if (root.has("accessToken")) accessToken = root.get("accessToken").asText();
                else if (root.has("token")) accessToken = root.get("token").asText();

                if (webhookUrl.isEmpty() || accessToken.isEmpty()) {
                    log.error("ERROR: Could not find webhookUrl or accessToken. Check JSON response.");
                    return;
                }

                log.info("Got Token. Submitting to: " + webhookUrl);
                
                Map<String, String> finalBody = new HashMap<>();
                finalBody.put("finalQuery", finalSqlQuery);
                HttpHeaders submitHeaders = new HttpHeaders();
                submitHeaders.setContentType(MediaType.APPLICATION_JSON);
                submitHeaders.set("Authorization", accessToken);
                HttpEntity<Map<String, String>> submitEntity = new HttpEntity<>(finalBody, submitHeaders);

                ResponseEntity<String> submitResponse = restTemplate.exchange(webhookUrl, HttpMethod.POST, submitEntity, String.class);
                log.info("FINAL SUBMISSION SUCCESS: " + submitResponse.getBody());

            } catch (Exception e) {
                log.error("Error: " + e.getMessage());
                e.printStackTrace();
            }
        };
    }
}
