package com.infinance.common.config;

import com.infinance.auth.config.JwtProperties;
import com.infinance.auth.config.OtpProperties;
import com.infinance.common.security.EncryptionProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionConfigurationValidatorTest {

    private AdminSecurityProperties validAdminProps() {
        AdminSecurityProperties admin = new AdminSecurityProperties();
        admin.setUsername("infinance-admin");
        admin.setPassword("Str0ng-Pr0d-P@ssword!");
        return admin;
    }

    private OtpProperties createValidProdOtpProperties() {
        OtpProperties otp = new OtpProperties();
        otp.setProvider("twilio");
        otp.setSecret("valid-production-otp-hmac-secret-at-least-32-chars");
        OtpProperties.TwilioProperties twilio = otp.getTwilio();
        twilio.setAccountSid("ACXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX");
        twilio.setAuthToken("XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX");
        twilio.setSmsFrom("+15005550006");
        twilio.setWhatsappFrom("+15005550007");
        return otp;
    }

    private ProductionConfigurationValidator validValidator() {
        JwtProperties jwtProps = new JwtProperties();
        jwtProps.setSecret("valid-production-jwt-secret-key-at-least-32-chars-long");
        EncryptionProperties encProps = new EncryptionProperties();
        encProps.setSecret("super-secret-prod-encryption-key-1234");
        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.datasource.url", "jdbc:mysql://prod-db:3306/infinance");
        env.setProperty("spring.datasource.username", "infinance_app");
        env.setProperty("spring.datasource.password", "secure-db-password-123");
        return new ProductionConfigurationValidator(jwtProps, encProps, createValidProdOtpProperties(),
                validAdminProps(), env);
    }

    @Test
    @DisplayName("Fails if JWT secret is dev default in production")
    void failsOnDevJwtSecret() {
        JwtProperties jwtProps = new JwtProperties();
        jwtProps.setSecret(ProductionConfigurationValidator.DEV_JWT_DEFAULT);

        EncryptionProperties encProps = new EncryptionProperties();
        encProps.setSecret("super-secret-prod-encryption-key-1234");

        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.datasource.url", "jdbc:mysql://prod-db:3306/infinance");
        env.setProperty("spring.datasource.username", "infinance_app");
        env.setProperty("spring.datasource.password", "secure-db-password-123");

        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                jwtProps, encProps, createValidProdOtpProperties(), validAdminProps(), env);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insecure development JWT secret");
    }

    @Test
    @DisplayName("Fails if encryption secret is dev default in production")
    void failsOnDevEncryptionSecret() {
        JwtProperties jwtProps = new JwtProperties();
        jwtProps.setSecret("valid-production-jwt-secret-key-at-least-32-chars-long");

        EncryptionProperties encProps = new EncryptionProperties();
        encProps.setSecret(ProductionConfigurationValidator.DEV_ENCRYPTION_DEFAULT_1);

        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.datasource.url", "jdbc:mysql://prod-db:3306/infinance");
        env.setProperty("spring.datasource.username", "infinance_app");
        env.setProperty("spring.datasource.password", "secure-db-password-123");

        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                jwtProps, encProps, createValidProdOtpProperties(), validAdminProps(), env);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insecure development encryption secret");
    }

    @Test
    @DisplayName("Fails if database is missing or H2 in production")
    void failsOnDevDatabase() {
        JwtProperties jwtProps = new JwtProperties();
        jwtProps.setSecret("valid-production-jwt-secret-key-at-least-32-chars-long");

        EncryptionProperties encProps = new EncryptionProperties();
        encProps.setSecret("super-secret-prod-encryption-key-1234");

        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.datasource.url", "jdbc:h2:mem:test");
        env.setProperty("spring.datasource.username", "sa");
        env.setProperty("spring.datasource.password", "");

        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                jwtProps, encProps, createValidProdOtpProperties(), validAdminProps(), env);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Production database URL");
    }

    @Test
    @DisplayName("Fails if OTP provider is dev in production profile")
    void failsOnDevOtpProvider() {
        JwtProperties jwtProps = new JwtProperties();
        jwtProps.setSecret("valid-production-jwt-secret-key-at-least-32-chars-long");

        EncryptionProperties encProps = new EncryptionProperties();
        encProps.setSecret("super-secret-prod-encryption-key-1234");

        OtpProperties otpProps = createValidProdOtpProperties();
        otpProps.setProvider("dev");

        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.datasource.url", "jdbc:mysql://prod-db:3306/infinance");
        env.setProperty("spring.datasource.username", "infinance_app");
        env.setProperty("spring.datasource.password", "secure-db-password-123");

        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                jwtProps, encProps, otpProps, validAdminProps(), env);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insecure development OTP provider ('dev')");
    }

    @Test
    @DisplayName("Fails if OTP secret is dev default or too short in production")
    void failsOnDevOtpSecret() {
        JwtProperties jwtProps = new JwtProperties();
        jwtProps.setSecret("valid-production-jwt-secret-key-at-least-32-chars-long");

        EncryptionProperties encProps = new EncryptionProperties();
        encProps.setSecret("super-secret-prod-encryption-key-1234");

        OtpProperties otpProps = createValidProdOtpProperties();
        otpProps.setSecret(OtpProperties.DEV_SECRET_DEFAULT);

        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.datasource.url", "jdbc:mysql://prod-db:3306/infinance");
        env.setProperty("spring.datasource.username", "infinance_app");
        env.setProperty("spring.datasource.password", "secure-db-password-123");

        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                jwtProps, encProps, otpProps, validAdminProps(), env);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insecure development OTP secret");
    }

    @Test
    @DisplayName("Fails if Twilio credentials are missing in production")
    void failsOnMissingTwilioCredentials() {
        JwtProperties jwtProps = new JwtProperties();
        jwtProps.setSecret("valid-production-jwt-secret-key-at-least-32-chars-long");

        EncryptionProperties encProps = new EncryptionProperties();
        encProps.setSecret("super-secret-prod-encryption-key-1234");

        OtpProperties otpProps = createValidProdOtpProperties();
        otpProps.getTwilio().setAccountSid("");

        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.datasource.url", "jdbc:mysql://prod-db:3306/infinance");
        env.setProperty("spring.datasource.username", "infinance_app");
        env.setProperty("spring.datasource.password", "secure-db-password-123");

        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                jwtProps, encProps, otpProps, validAdminProps(), env);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Twilio credentials and senders");
    }

    @Test
    @DisplayName("Fails if admin username is default 'admin' in production")
    void failsOnDefaultAdminUsername() {
        AdminSecurityProperties admin = new AdminSecurityProperties(); // defaults: username=admin, password=change-me
        admin.setPassword("Str0ng-Pr0d-P@ssword!");

        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                createJwt(), createEnc(), createValidProdOtpProperties(), admin, createEnv());

        assertThatThrownBy(validator::validateAdminCredentials)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Admin username must not be the default 'admin'");
    }

    @Test
    @DisplayName("Fails if admin password is default 'change-me' in production")
    void failsOnDefaultAdminPassword() {
        AdminSecurityProperties admin = new AdminSecurityProperties();
        admin.setUsername("infinance-admin");
        // password remains default 'change-me'

        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                createJwt(), createEnc(), createValidProdOtpProperties(), admin, createEnv());

        assertThatThrownBy(validator::validateAdminCredentials)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Admin password must not be the default 'change-me'");
    }

    @Test
    @DisplayName("Passes when all production configurations are valid and secure")
    void passesOnValidProductionConfig() {
        assertThatCode(validValidator()::validate).doesNotThrowAnyException();
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private JwtProperties createJwt() {
        JwtProperties j = new JwtProperties();
        j.setSecret("valid-production-jwt-secret-key-at-least-32-chars-long");
        return j;
    }

    private EncryptionProperties createEnc() {
        EncryptionProperties e = new EncryptionProperties();
        e.setSecret("super-secret-prod-encryption-key-1234");
        return e;
    }

    private MockEnvironment createEnv() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.datasource.url", "jdbc:mysql://prod-db:3306/infinance");
        env.setProperty("spring.datasource.username", "infinance_app");
        env.setProperty("spring.datasource.password", "secure-db-password-123");
        return env;
    }
}
