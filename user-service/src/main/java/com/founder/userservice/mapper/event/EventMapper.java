package com.founder.userservice.mapper.event;

import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.event.profile.ProfileUpdatedEvent;
import com.founder.userservice.event.user.UserCreatedEvent;
import com.founder.userservice.event.user.UserDeletedEvent;
import com.founder.userservice.event.user.UserDeactivatedEvent;
import com.founder.userservice.event.user.UserReactivatedEvent;
import com.founder.userservice.event.user.UserUpdatedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface EventMapper {

    @Mapping(source = "id", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    @Mapping(source = "userNameField", target = "userName")
    UserCreatedEvent toUserCreatedEvent(User user);

    @Mapping(source = "id", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    @Mapping(source = "userNameField", target = "userName")
    UserUpdatedEvent toUserUpdatedEvent(User user);

    @Mapping(source = "user.id", target = "userId")
    ProfileUpdatedEvent toProfileUpdatedEvent(UserProfile profile);

    default UserDeactivatedEvent toUserDeactivatedEvent(Integer userId) {
        return new UserDeactivatedEvent(userId);
    }

    @Mapping(source = "id", target = "userId")
    @Mapping(source = "userNameField", target = "userName")
    @Mapping(source = "profile.bio", target = "bio")
    @Mapping(source = "profile.education", target = "education")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "profile.location", target = "location")
    UserReactivatedEvent toUserReactivatedEvent(User user);

    default UserDeletedEvent toUserDeletedEvent(Integer userId) {
        return new UserDeletedEvent(userId);
    }
}
