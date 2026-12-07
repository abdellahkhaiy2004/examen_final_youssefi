package org.sid.beneficiaryservice.command.aggregates;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests of the private method {@code isRibValid} that simulates the external RIB-validation service. */
class RibValidationTest {

    private final BeneficiaryAggregate aggregate = new BeneficiaryAggregate();

    private boolean isRibValid(String rib) {
        Boolean valid = ReflectionTestUtils.invokeMethod(aggregate, "isRibValid", rib);
        return Boolean.TRUE.equals(valid);
    }

    @ParameterizedTest
    @ValueSource(strings = {"011780000012345678901296", "181010000009876543210958", "225330000000000055550146"})
    void acceptsKnownValidRibs(String rib) {
        assertThat(isRibValid(rib)).isTrue();
    }

    @Test
    void acceptsRibsComputedWithTheKeyFormula() {
        assertThat(RibSamples.VALID_RIB).isEqualTo("011780000012345678901296");
        assertThat(isRibValid(RibSamples.withKey("0000000000000000000001"))).isTrue();
        assertThat(isRibValid(RibSamples.withKey("9999999999999999999999"))).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "123",                         // too short
            "0117800000123456789012961",   // 25 digits
            "01178000001234567890129A",    // not only digits
            "0117 8000 0012 3456 7890 12", // spaces
            "011780000012345678901200",    // bad key
            "011780000012345678901297"     // key off by one
    })
    void rejectsInvalidRibs(String rib) {
        assertThat(isRibValid(rib)).isFalse();
    }
}
