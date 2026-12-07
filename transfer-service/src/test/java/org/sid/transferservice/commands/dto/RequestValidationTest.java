package org.sid.transferservice.commands.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sid.commonapi.enums.TransferType;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Shape checks of the request bodies, done by Bean Validation before any command is sent. */
class RequestValidationTest {

    private static final String RIB = "011780000012345678901296";
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void validRequestHasNoViolation() {
        assertThat(validator.validate(request(new BigDecimal("1500.50"), "Rent"))).isEmpty();
    }

    @Test
    void descriptionLongerThan255CharactersIsRefused() {
        assertThat(fields(validator.validate(request(new BigDecimal("1500"), "d".repeat(256)))))
                .containsExactly("description");
    }

    @Test
    void amountWithMoreThanTwoDecimalsIsRefused() {
        assertThat(fields(validator.validate(request(new BigDecimal("100.004"), null))))
                .containsExactly("amount");
    }

    @Test
    void reasonLongerThan255CharactersIsRefused() {
        assertThat(validator.validate(new TransferReasonRequestDTO("r".repeat(256)))).hasSize(1);
        assertThat(validator.validate(new TransferReasonRequestDTO("r".repeat(255)))).isEmpty();
    }

    private static CreateTransferRequestDTO request(BigDecimal amount, String description) {
        return new CreateTransferRequestDTO("beneficiary-1", RIB, amount, description, TransferType.NORMAL);
    }

    private static <T> Set<String> fields(Set<ConstraintViolation<T>> violations) {
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }
}
