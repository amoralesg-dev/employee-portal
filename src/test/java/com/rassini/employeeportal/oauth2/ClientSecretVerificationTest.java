package com.rassini.employeeportal.oauth2;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class ClientSecretVerificationTest {

    @Test
    void verificarSecret() {

        // 1. PASSWORD ORIGINAL DE POSTMAN
        // Authorization -> Basic Auth -> Password
        String secret = "Au3v3exuElEPICb04zHhXyudwrzeL6kh";

        // 2. HASH BCRYPT DE MYSQL
        // Tabla iam.oauth_clients, columna client_secret
        String hash = "$2a$10$DW0zInE6Jxp4yi77oDZBc.4tJ8cof.1N9g.9I3ezoXXH5JeWxq.qK";

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        boolean coincide = encoder.matches(secret, hash);

        System.out.println("================================");
        System.out.println("COINCIDEN: " + coincide);
        System.out.println("================================");

        assertTrue(coincide, "El secreto no coincide con IAM");
    }
}