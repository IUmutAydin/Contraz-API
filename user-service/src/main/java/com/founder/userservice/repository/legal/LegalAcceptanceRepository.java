package com.founder.userservice.repository.legal;

import com.founder.userservice.entity.legal.LegalAcceptance;
import com.founder.userservice.entity.legal.LegalDocumentKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LegalAcceptanceRepository extends JpaRepository<LegalAcceptance, Integer> {

    Optional<LegalAcceptance> findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
            Integer userId,
            LegalDocumentKey documentKey,
            String documentVersion,
            String locale);

    List<LegalAcceptance> findAllByUser_IdOrderByAcceptedAtDesc(Integer userId);
}
