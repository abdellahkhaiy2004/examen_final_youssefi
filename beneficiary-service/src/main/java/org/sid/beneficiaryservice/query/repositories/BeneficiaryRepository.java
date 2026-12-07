package org.sid.beneficiaryservice.query.repositories;

import org.sid.beneficiaryservice.query.entities.Beneficiary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, String> {

    /** Escape character declared in the LIKE clauses of {@link #search(String)}. */
    char LIKE_ESCAPE = '\\';

    /**
     * Case-insensitive "contains" search on first name, last name and RIB.
     * <p>
     * The keyword must first go through {@link #escapeLikePattern(String)} so that {@code %} and
     * {@code _} typed by the user are searched literally instead of acting as wildcards.
     */
    @Query("""
            select b from Beneficiary b
            where lower(b.firstName) like lower(concat('%', :keyword, '%')) escape '\\'
               or lower(b.lastName)  like lower(concat('%', :keyword, '%')) escape '\\'
               or lower(b.rib)       like lower(concat('%', :keyword, '%')) escape '\\'
            order by b.lastName, b.firstName
            """)
    List<Beneficiary> search(@Param("keyword") String keyword);

    /** Escapes the LIKE wildcards ({@code %}, {@code _}) and the escape character itself. */
    static String escapeLikePattern(String keyword) {
        StringBuilder escaped = new StringBuilder(keyword.length());
        for (char c : keyword.toCharArray()) {
            if (c == LIKE_ESCAPE || c == '%' || c == '_') {
                escaped.append(LIKE_ESCAPE);
            }
            escaped.append(c);
        }
        return escaped.toString();
    }
}
