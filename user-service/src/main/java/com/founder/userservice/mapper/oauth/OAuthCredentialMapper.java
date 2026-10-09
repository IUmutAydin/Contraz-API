package com.founder.userservice.mapper.oauth;

import com.founder.userservice.dto.request.authentication.OAuthOnboardingRequest;
import com.founder.userservice.dto.request.authentication.OAuthSignInRequest;
import com.founder.userservice.service.oauth.OAuthTokenCredential;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface OAuthCredentialMapper {

    OAuthTokenCredential toCredential(OAuthSignInRequest request);

    OAuthTokenCredential toCredential(OAuthOnboardingRequest request);
}
