package org.sid.beneficiaryservice.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.axonframework.serialization.SerializedObject;
import org.axonframework.serialization.json.JacksonSerializer;
import org.junit.jupiter.api.Test;
import org.sid.beneficiaryservice.query.dto.BeneficiariesResponseDTO;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.events.BeneficiaryCreatedEvent;
import org.sid.commonapi.events.BeneficiaryDeletedEvent;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that the Axon Jackson serializer (configured with {@code axon.serializer.*: jackson}) handles
 * the shared records and the {@code java.time} types, as they travel through Axon Server.
 */
class JacksonSerializationTest {

    /** Same set-up as the Spring Boot ObjectMapper reused by Axon: java.time support, ISO dates. */
    private final JacksonSerializer serializer = JacksonSerializer.builder()
            .objectMapper(new ObjectMapper()
                    .registerModule(new JavaTimeModule())
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS))
            .lenientDeserialization()
            .build();

    private <T> T roundTrip(T value) {
        SerializedObject<byte[]> serialized = serializer.serialize(value, byte[].class);
        return serializer.deserialize(serialized);
    }

    @Test
    void eventRecordsSurviveSerialization() {
        BeneficiaryCreatedEvent created = new BeneficiaryCreatedEvent(
                "b-1", "Abdellah", "Khaiy", "011780000012345678901296", PersonType.PHYSIQUE);

        assertThat(roundTrip(created)).isEqualTo(created);
        assertThat(roundTrip(new BeneficiaryDeletedEvent("b-1"))).isEqualTo(new BeneficiaryDeletedEvent("b-1"));
    }

    @Test
    void instantIsSerializedAsIsoString() {
        Instant now = Instant.parse("2026-12-07T10:15:30.123Z");
        SerializedObject<String> serialized = serializer.serialize(Map.of("timestamp", now), String.class);

        assertThat(serialized.getData()).contains("2026-12-07T10:15:30.123Z");
    }

    @Test
    void wrappedListResponseKeepsItsElementType() {
        BeneficiariesResponseDTO response = new BeneficiariesResponseDTO(List.of(
                new BeneficiaryResponse("b-1", "Abdellah", "Khaiy", "011780000012345678901296", PersonType.PHYSIQUE),
                new BeneficiaryResponse("b-2", "Atlas", "SARL", "181010000009876543210958", PersonType.MORALE)));

        BeneficiariesResponseDTO deserialized = roundTrip(response);

        assertThat(deserialized).isEqualTo(response);
        assertThat(deserialized.beneficiaries()).allSatisfy(b -> assertThat(b).isInstanceOf(BeneficiaryResponse.class));
    }

    /** The reason of the wrapper: a bare list comes back as a list of maps. */
    @Test
    void bareListLosesItsElementType() {
        List<BeneficiaryResponse> list = List.of(
                new BeneficiaryResponse("b-1", "Abdellah", "Khaiy", "011780000012345678901296", PersonType.PHYSIQUE));

        List<?> deserialized = roundTrip(new ArrayList<>(list));

        assertThat(deserialized.getFirst()).isInstanceOf(Map.class);
    }
}
