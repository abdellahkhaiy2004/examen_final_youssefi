package org.sid.beneficiaryservice.query.repositories;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sid.beneficiaryservice.query.entities.Beneficiary;
import org.sid.commonapi.enums.PersonType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JPA slice test of the search query on an embedded H2 database
 * (only the JPA layer is started: no Axon Server, Eureka or config-service).
 */
@DataJpaTest(properties = {
        "spring.cloud.config.enabled=false",
        "spring.config.import="
})
class BeneficiaryRepositoryTest {

    @Autowired
    private BeneficiaryRepository repository;

    @BeforeEach
    void setUp() {
        repository.saveAll(List.of(
                beneficiary("b-1", "Abdellah", "Khaiy", "011780000012345678901296", PersonType.PHYSIQUE),
                beneficiary("b-2", "Atlas", "Logistique_SARL", "181010000009876543210958", PersonType.MORALE),
                beneficiary("b-3", "Sara", "Bennani 100%", "225330000000000055550146", PersonType.PHYSIQUE)));
    }

    @Test
    void searchIsCaseInsensitiveOnNamesAndRib() {
        assertThat(ids("KHA")).containsExactly("b-1");
        assertThat(ids("atl")).containsExactly("b-2");
        assertThat(ids("2253300")).containsExactly("b-3");
    }

    @Test
    void emptyKeywordMatchesEverything() {
        assertThat(ids("")).containsExactlyInAnyOrder("b-1", "b-2", "b-3");
    }

    @Test
    void wildcardsAreSearchedLiterally() {
        assertThat(ids("_")).containsExactly("b-2");
        assertThat(ids("%")).containsExactly("b-3");
        assertThat(ids("\\")).isEmpty();
    }

    @Test
    void escapeLikePatternEscapesWildcardsAndTheEscapeCharacter() {
        assertThat(BeneficiaryRepository.escapeLikePattern("a%b_c\\d")).isEqualTo("a\\%b\\_c\\\\d");
        assertThat(BeneficiaryRepository.escapeLikePattern("Khaiy")).isEqualTo("Khaiy");
    }

    private List<String> ids(String keyword) {
        return repository.search(BeneficiaryRepository.escapeLikePattern(keyword)).stream()
                .map(Beneficiary::getId)
                .toList();
    }

    private static Beneficiary beneficiary(String id, String firstName, String lastName, String rib, PersonType type) {
        return new Beneficiary(id, firstName, lastName, rib, type);
    }
}
