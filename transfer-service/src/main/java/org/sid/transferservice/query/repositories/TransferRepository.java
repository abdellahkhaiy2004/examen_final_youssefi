package org.sid.transferservice.query.repositories;

import org.sid.commonapi.enums.TransferStatus;
import org.sid.transferservice.query.entities.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TransferRepository extends JpaRepository<Transfer, String> {

    List<Transfer> findAllByOrderByDateDesc();

    List<Transfer> findByStatusOrderByDateDesc(TransferStatus status);

    List<Transfer> findByBeneficiaryIdOrderByDateDesc(String beneficiaryId);
}
