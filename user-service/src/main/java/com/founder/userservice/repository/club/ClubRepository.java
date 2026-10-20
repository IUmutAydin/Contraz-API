package com.founder.userservice.repository.club;

import com.founder.userservice.entity.club.Club;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import jakarta.persistence.Tuple;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClubRepository extends JpaRepository<Club, Integer> {

    Optional<Club> findByIdAndDeletedFalse(Integer id);

    Page<Club> findAllByDeletedFalse(Pageable pageable);

    @Query("""
            select club
            from Club club
            where club.deleted = false
              and lower(club.title) like lower(concat('%', :query, '%'))
            """)
    Page<Club> searchActiveClubs(@Param("query") String query, Pageable pageable);

    @Query(value = """
            select club as club, count(membership) as memberCount
            from Club club
            left join ClubMembership membership
              on membership.club = club and membership.status = :status
            where club.deleted = false
              and lower(club.title) like lower(concat('%', :query, '%'))
            group by club
            order by count(membership) desc, club.id asc
            """, countQuery = """
            select count(club)
            from Club club
            where club.deleted = false
              and lower(club.title) like lower(concat('%', :query, '%'))
            """)
    Page<Tuple> findActiveClubsByMemberCount(@Param("query") String query,
                                             @Param("status") ClubMembershipStatus status,
                                             Pageable pageable);

}
