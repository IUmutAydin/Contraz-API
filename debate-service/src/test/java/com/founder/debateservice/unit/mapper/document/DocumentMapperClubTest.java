package com.founder.debateservice.unit.mapper.document;

import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.mapper.document.DocumentMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentMapperClubTest {

    private final DocumentMapper mapper = Mappers.getMapper(DocumentMapper.class);

    @Test
    void toClubEmbed_mapsOnlyIdTitleAndBanner() {
        var event = new DebateUpdatedEvent(1, "Debate", "Description", 42,
                Instant.parse("2026-08-30T00:00:00Z"), "DRAFT", "TEAM", "CLUB", "tr",
                4, null, 60, "Rules", List.of("tag"), false, 7, "Club", "banner-7");

        var embed = mapper.toClubEmbed(event);

        assertThat(embed.getClubId()).isEqualTo(7);
        assertThat(embed.getTitle()).isEqualTo("Club");
        assertThat(embed.getBannerRef()).isEqualTo("banner-7");
    }

    @Test
    void toClubInfo_mapsOnlyStoredClubFields() {
        var embed = new com.founder.debateservice.document.debate.embed.ClubEmbed(7, "Club", "banner-7");

        var info = mapper.toClubInfo(embed);

        assertThat(info.clubId()).isEqualTo(7);
        assertThat(info.title()).isEqualTo("Club");
        assertThat(info.bannerRef()).isEqualTo("banner-7");
        assertThat(info.description()).isNull();
        assertThat(info.rules()).isNull();
        assertThat(info.visibility()).isNull();
        assertThat(info.deleted()).isFalse();
    }
}
