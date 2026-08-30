package com.founder.userservice.unit.entity.club;

import com.founder.userservice.entity.club.ClubMembership;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClubMembershipMappingTest {

    @Test
    void associations_areLazyAndCascadeOnParentDelete() throws NoSuchFieldException {
        var club = ClubMembership.class.getDeclaredField("club");
        var user = ClubMembership.class.getDeclaredField("user");

        assertThat(club.getAnnotation(ManyToOne.class).fetch()).isEqualTo(FetchType.LAZY);
        assertThat(user.getAnnotation(ManyToOne.class).fetch()).isEqualTo(FetchType.LAZY);
        assertThat(club.getAnnotation(OnDelete.class).action()).isEqualTo(OnDeleteAction.CASCADE);
        assertThat(user.getAnnotation(OnDelete.class).action()).isEqualTo(OnDeleteAction.CASCADE);
        assertThat(club.getAnnotation(JoinColumn.class).name()).isEqualTo("club_id");
        assertThat(user.getAnnotation(JoinColumn.class).name()).isEqualTo("user_id");
    }
}
