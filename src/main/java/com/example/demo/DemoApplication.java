package com.example.demo;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@SpringBootApplication
public class DemoApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

    @Override
    public void run(String... args) {
        RestTemplate http = new RestTemplate();

        try {
            // 1) Generate webhook + token
            String genUrl = "https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA";

            Map<String, String> req = new HashMap<>();
            req.put("name", "Chaitanya Agarwal");  // <-- change if required
            req.put("regNo", "22BCE1234");         // <-- put your regNo
            req.put("email", "your@email.com");    // <-- put your email

            ResponseEntity<Map> genResp = http.postForEntity(genUrl, req, Map.class);

            if (!genResp.getStatusCode().is2xxSuccessful() || genResp.getBody() == null) {
                throw new RuntimeException("Failed to get webhook/token: " + genResp);
            }

            String webhookUrl = (String) genResp.getBody().get("webhook");
            String accessToken = (String) genResp.getBody().get("accessToken");

            System.out.println("Webhook: " + webhookUrl);
            System.out.println("Token:   " + accessToken);

            // 2) Choose SQL query based on regNo last 2 digits (odd/even)
            String reg = req.get("regNo");
            String digits = reg.replaceAll("\\D", "");
            int last2 = digits.isEmpty() ? 0 : Integer.parseInt(digits.substring(Math.max(0, digits.length() - 2)));
            boolean isOdd = (last2 % 2) == 1;

            // ---- SQL for Question 1 (Odd regNo) ----
            String finalQueryQ1 =
                    "SELECT p.AMOUNT AS SALARY,\n" +
                    "       CONCAT(e.FIRST_NAME, ' ', e.LAST_NAME) AS NAME,\n" +
                    "       TIMESTAMPDIFF(YEAR, e.DOB, CURDATE()) AS AGE,\n" +
                    "       d.DEPARTMENT_NAME\n" +
                    "FROM PAYMENTS p\n" +
                    "JOIN EMPLOYEE e   ON e.EMP_ID = p.EMP_ID\n" +
                    "JOIN DEPARTMENT d ON d.DEPARTMENT_ID = e.DEPARTMENT\n" +
                    "WHERE DAY(p.PAYMENT_TIME) <> 1\n" +
                    "ORDER BY p.AMOUNT DESC\n" +
                    "LIMIT 1;";

            // ---- SQL for Question 2 (Even regNo) ----
            String finalQueryQ2 =
                    "SELECT e1.EMP_ID,\n" +
                    "       e1.FIRST_NAME,\n" +
                    "       e1.LAST_NAME,\n" +
                    "       d.DEPARTMENT_NAME,\n" +
                    "       SUM(CASE WHEN e2.DOB > e1.DOB THEN 1 ELSE 0 END) AS YOUNGER_EMPLOYEES_COUNT\n" +
                    "FROM EMPLOYEE e1\n" +
                    "LEFT JOIN EMPLOYEE e2\n" +
                    "  ON e2.DEPARTMENT = e1.DEPARTMENT AND e2.EMP_ID <> e1.EMP_ID\n" +
                    "LEFT JOIN DEPARTMENT d ON d.DEPARTMENT_ID = e1.DEPARTMENT\n" +
                    "GROUP BY e1.EMP_ID, e1.FIRST_NAME, e1.LAST_NAME, d.DEPARTMENT_NAME\n" +
                    "ORDER BY e1.EMP_ID DESC;";

            String finalQuery = isOdd ? finalQueryQ1 : finalQueryQ2;

            // 3) Submit the SQL query to webhook
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", accessToken);

            Map<String, String> body = new HashMap<>();
            body.put("finalQuery", finalQuery);

            HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, headers);
            ResponseEntity<String> submitResp = http.postForEntity(webhookUrl, entity, String.class);

            System.out.println("Submit Response: " + submitResp.getStatusCode());
            System.out.println("Body: " + submitResp.getBody());

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
