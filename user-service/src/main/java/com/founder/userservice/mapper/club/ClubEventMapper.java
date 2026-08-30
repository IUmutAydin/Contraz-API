package com.founder.userservice.mapper.club;

import com.founder.userservice.entity.club.Club;
import com.founder.userservice.entity.club.ClubMembership;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.event.club.ClubCreatedEvent;
import com.founder.userservice.event.club.ClubMemberAcceptedEvent;
import com.founder.userservice.event.club.ClubMemberDeclinedEvent;
import com.founder.userservice.event.club.ClubMemberInvitedEvent;
import com.founder.userservice.event.club.ClubMemberJoinedEvent;
import com.founder.userservice.event.club.ClubMemberJoinRequestedEvent;
import com.founder.userservice.event.club.ClubMemberKickedEvent;
import com.founder.userservice.event.club.ClubMemberLeftEvent;
import com.founder.userservice.event.club.ClubMemberModeratorAssignedEvent;
import com.founder.userservice.event.club.ClubMemberModeratorRemovedEvent;
import com.founder.userservice.event.club.ClubMemberUnkickedEvent;
import com.founder.userservice.event.club.ClubUpdatedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ClubEventMapper {

    @Mapping(source = "id", target = "clubId")
    ClubCreatedEvent toCreatedEvent(Club club);

    @Mapping(source = "id", target = "clubId")
    ClubUpdatedEvent toUpdatedEvent(Club club);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberJoinedEvent toJoinedEvent(ClubMembership membership, Club club, User member, Integer actorUserId);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberInvitedEvent toInvitedEvent(ClubMembership membership, Club club, User member,
                                          Integer actorUserId, List<Integer> recipientUserIds);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberAcceptedEvent toAcceptedEvent(ClubMembership membership, Club club, User member,
                                            Integer actorUserId, List<Integer> recipientUserIds);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberDeclinedEvent toDeclinedEvent(ClubMembership membership, Club club, User member,
                                            Integer actorUserId, List<Integer> recipientUserIds);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberLeftEvent toLeftEvent(ClubMembership membership, Club club, User member, Integer actorUserId);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberKickedEvent toKickedEvent(ClubMembership membership, Club club, User member,
                                        Integer actorUserId, List<Integer> recipientUserIds);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberUnkickedEvent toUnkickedEvent(ClubMembership membership, Club club, User member, Integer actorUserId);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberJoinRequestedEvent toJoinRequestedEvent(ClubMembership membership, Club club, User member,
                                                     Integer actorUserId, List<Integer> recipientUserIds);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.id", target = "userId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberModeratorAssignedEvent toModeratorAssignedEvent(ClubMembership membership, Club club, User member,
                                                              Integer actorUserId, List<Integer> recipientUserIds);

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "member.firstName", target = "userFirstName")
    @Mapping(source = "member.lastName", target = "userLastName")
    @Mapping(source = "member.userNameField", target = "userName")
    @Mapping(source = "member.profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    ClubMemberModeratorRemovedEvent toModeratorRemovedEvent(ClubMembership membership, Club club, User member,
                                                            Integer actorUserId, List<Integer> recipientUserIds);
}
