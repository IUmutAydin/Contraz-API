package com.founder.userservice.mapper.oauth;

import com.founder.userservice.entity.oauth.OAuthIdentity;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.service.oauth.VerifiedOAuthIdentity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface OAuthIdentityMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "provider", source = "identity.provider")
    @Mapping(target = "subject", source = "identity.subject")
    @Mapping(target = "user", source = "user")
    @Mapping(target = "appleRefreshTokenCiphertext", ignore = true)
    OAuthIdentity toIdentity(VerifiedOAuthIdentity identity, User user);
}
