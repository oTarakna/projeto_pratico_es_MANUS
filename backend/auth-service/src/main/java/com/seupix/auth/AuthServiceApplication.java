package com.seupix.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Microsserviço de Autenticação do SeuPix.
 *
 * Responsável por:
 * - US02: Autenticação biométrica
 * - US09: MFA para especialistas de suporte
 * - US19: Cadastro do tutor
 * - US27: Login do tutor
 * - US32: Cadastro do idoso
 * - US33: Login do idoso
 */
@SpringBootApplication
@EnableConfigurationProperties
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
