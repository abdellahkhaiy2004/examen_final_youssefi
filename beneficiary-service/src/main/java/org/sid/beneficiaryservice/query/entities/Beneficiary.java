package org.sid.beneficiaryservice.query.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.sid.beneficiaryservice.command.aggregates.BeneficiaryAggregate;
import org.sid.commonapi.enums.PersonType;

/** Read model of a beneficiary (projection of the beneficiary events). */
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder @ToString
public class Beneficiary {
    @Id
    private String id;
    @Column(length = BeneficiaryAggregate.MAX_NAME_LENGTH)
    private String firstName;
    @Column(length = BeneficiaryAggregate.MAX_NAME_LENGTH)
    private String lastName;
    @Column(length = 24)
    private String rib;
    @Enumerated(EnumType.STRING)
    private PersonType type;
}
