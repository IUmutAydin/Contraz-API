package com.founder.userservice.mapper;

import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.UserProfile;
import com.founder.userservice.kafka.event.*;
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

    default UserSoftDeletedEvent toUserSoftDeletedEvent(Integer userId) {
        return new UserSoftDeletedEvent(userId);
    }

    default UserDeletedEvent toUserDeletedEvent(Integer userId) {
        return new UserDeletedEvent(userId);
    }
}
