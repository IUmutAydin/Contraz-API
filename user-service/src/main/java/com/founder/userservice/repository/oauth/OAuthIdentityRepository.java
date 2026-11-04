package com.founder.userservice.repository.oauth;

import com.founder.userservice.entity.oauth.OAuthIdentity;
import com.founder.userservice.entity.oauth.OAuthProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OAuthIdentityRepository extends JpaRepository<OAuthIdentity, Integer> {

    Optional<OAuthIdentity> findByProviderAndSubject(OAuthProvider provider, String subject);

    Optional<OAuthIdentity> findByProviderAndSubjectAndUser_Id(
            OAuthProvider provider, String subject, Integer userId);

    boolean existsByUser_IdAndProvider(Integer userId, OAuthProvider provider);
}
