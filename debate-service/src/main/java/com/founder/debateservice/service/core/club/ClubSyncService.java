package com.founder.debateservice.service.core.club;

import com.founder.debateservice.entity.club.Club;
import com.founder.debateservice.entity.club.ClubMembership;
import com.founder.debateservice.entity.club.ClubMembershipRole;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import com.founder.debateservice.entity.club.ClubVisibility;
import com.founder.debateservice.exception.error.club.ClubException;
import com.founder.debateservice.kafka.inbound.club.ClubCreatedEvent;
import com.founder.debateservice.kafka.inbound.club.ClubDeletedEvent;
import com.founder.debateservice.kafka.inbound.club.ClubMembershipEvent;
import com.founder.debateservice.kafka.inbound.club.ClubUpdatedEvent;
import com.founder.debateservice.repository.club.ClubMembershipRepository;
import com.founder.debateservice.repository.club.ClubRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.founder.debateservice.exception.handler.BusinessErrorCodes.CLUB_NOT_FOUND;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClubSyncService {

    private final ClubRepository clubRepository;
    private final ClubMembershipRepository membershipRepository;

    @Transactional
    public void syncCreated(ClubCreatedEvent event) {
        var club = clubRepository.findById(event.clubId()).orElseGet(() -> Club.builder()
                .id(event.clubId())
                .build());
        club.setTitle(event.title());
        club.setDescription(event.description());
        club.setRules(event.rules());
        club.setBannerRef(event.bannerRef());
        club.setVisibility(ClubVisibility.valueOf(event.visibility()));
        club.setCreatorUserId(event.creatorUserId());
        club.setDeleted(event.deleted());
        clubRepository.save(club);
    }

    @Transactional
    public void syncUpdated(ClubUpdatedEvent event) {
        var club = clubRepository.findById(event.clubId()).orElseGet(() -> Club.builder()
                .id(event.clubId())
                .build());
        club.setTitle(event.title());
        club.setDescription(event.description());
        club.setRules(event.rules());
        club.setBannerRef(event.bannerRef());
        club.setVisibility(ClubVisibility.valueOf(event.visibility()));
        club.setCreatorUserId(event.creatorUserId());
        club.setDeleted(event.deleted());
        clubRepository.save(club);
    }

    @Transactional
    public void syncDeleted(ClubDeletedEvent event) {
        clubRepository.findById(event.clubId()).ifPresent(club -> {
            club.setDeleted(true);
            clubRepository.save(club);
        });
    }

    @Transactional
    public void syncMembership(ClubMembershipEvent event) {
        if (!clubRepository.existsById(event.clubId())) {
            throw new ClubException(CLUB_NOT_FOUND);
        }
        var membership = membershipRepository.findByClubIdAndUserId(event.clubId(), event.userId())
                .orElseGet(() -> ClubMembership.builder()
                        .clubId(event.clubId())
                        .userId(event.userId())
                        .build());
        membership.setRole(ClubMembershipRole.valueOf(event.role()));
        membership.setStatus(ClubMembershipStatus.valueOf(event.status()));
        membershipRepository.save(membership);
    }

}
