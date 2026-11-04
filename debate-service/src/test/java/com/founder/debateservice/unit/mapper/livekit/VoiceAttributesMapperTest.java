package com.founder.debateservice.unit.mapper.livekit;

import com.founder.debateservice.mapper.livekit.VoiceAttributesMapper;
import com.founder.debateservice.service.livekit.VoiceAttributesState;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VoiceAttributesMapperTest {

    private final VoiceAttributesMapper mapper = Mappers.getMapper(VoiceAttributesMapper.class);

    @Test
    void toAttributes_fullState_coversSchemaKeysWithValues() {
        VoiceAttributesState state = VoiceAttributesState.builder()
                .role("MODERATOR")
                .side("FOR")
                .mic("GRANTED")
                .micBy(7)
                .micAt(1712000000L)
                .hand(1)
                .handAt(1712000100L)
                .budget(180)
                .budgetLeft(180)
                .track("PA_track-1")
                .build();

        Map<String, String> attributes = mapper.toAttributes(state);

        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("cz.v", "1");
        expected.put("cz.role", "MODERATOR");
        expected.put("cz.side", "FOR");
        expected.put("cz.mic", "GRANTED");
        expected.put("cz.micBy", "7");
        expected.put("cz.micAt", "1712000000");
        expected.put("cz.hand", "1");
        expected.put("cz.handAt", "1712000100");
        expected.put("cz.budget", "180");
        expected.put("cz.budgetLeft", "180");
        expected.put("cz.track", "PA_track-1");
        assertThat(attributes).containsExactlyInAnyOrderEntriesOf(expected);
        assertThat(attributes).hasSize(11);
    }

    @Test
    void toAttributes_micGrantDelta_onlyMicKeys() {
        VoiceAttributesState state = VoiceAttributesState.builder()
                .mic("GRANTED")
                .micBy(7)
                .micAt(1712000000L)
                .build();

        Map<String, String> attributes = mapper.toAttributes(state);

        assertThat(attributes).containsExactlyInAnyOrderEntriesOf(Map.of(
                "cz.v", "1",
                "cz.mic", "GRANTED",
                "cz.micBy", "7",
                "cz.micAt", "1712000000"
        ));
        assertThat(attributes).doesNotContainKeys("cz.hand", "cz.handAt", "cz.track");
    }

    @Test
    void toAttributes_micRevokeDelta_preservesHandAndTrackByOmission() {
        VoiceAttributesState state = VoiceAttributesState.builder()
                .mic("REVOKED")
                .micBy(7)
                .micAt(1712000000L)
                .build();

        Map<String, String> attributes = mapper.toAttributes(state);

        assertThat(attributes).containsExactlyInAnyOrderEntriesOf(Map.of(
                "cz.v", "1",
                "cz.mic", "REVOKED",
                "cz.micBy", "7",
                "cz.micAt", "1712000000"
        ));
        assertThat(attributes).doesNotContainKeys("cz.hand", "cz.handAt", "cz.track");
    }

    @Test
    void toAttributes_micRevokeWithDiscoveredTrack_includesTrackKey() {
        VoiceAttributesState state = VoiceAttributesState.builder()
                .mic("REVOKED")
                .micBy(7)
                .micAt(1712000000L)
                .track("PA_track-9")
                .build();

        Map<String, String> attributes = mapper.toAttributes(state);

        assertThat(attributes).containsExactlyInAnyOrderEntriesOf(Map.of(
                "cz.v", "1",
                "cz.mic", "REVOKED",
                "cz.micBy", "7",
                "cz.micAt", "1712000000",
                "cz.track", "PA_track-9"
        ));
        assertThat(attributes).doesNotContainKeys("cz.hand", "cz.handAt");
    }

    @Test
    void toAttributes_handState_onlyHandKeys() {
        VoiceAttributesState raised = VoiceAttributesState.builder()
                .hand(1)
                .handAt(1712000100L)
                .build();
        Map<String, String> raisedAttributes = mapper.toAttributes(raised);
        assertThat(raisedAttributes).containsExactlyInAnyOrderEntriesOf(Map.of(
                "cz.v", "1",
                "cz.hand", "1",
                "cz.handAt", "1712000100"
        ));

        VoiceAttributesState lowered = VoiceAttributesState.builder()
                .hand(0)
                .handAt(0L)
                .build();
        Map<String, String> loweredAttributes = mapper.toAttributes(lowered);
        assertThat(loweredAttributes).containsExactlyInAnyOrderEntriesOf(Map.of(
                "cz.v", "1",
                "cz.hand", "0",
                "cz.handAt", "0"
        ));
    }

    @Test
    void toAttributes_nullState_onlySchemaVersion() {
        Map<String, String> attributes = mapper.toAttributes(null);

        assertThat(attributes).containsExactlyInAnyOrderEntriesOf(Map.of("cz.v", "1"));
    }

    @Test
    void toAttributes_nullFieldsOmitted_schemaVersionAlwaysPresent() {
        VoiceAttributesState state = VoiceAttributesState.builder()
                .role("PARTICIPANT")
                .build();

        Map<String, String> attributes = mapper.toAttributes(state);

        assertThat(attributes)
                .containsOnlyKeys("cz.v", "cz.role")
                .containsEntry("cz.v", "1");
    }

    @Test
    void toInitialAttributes_tokenStateWithDefaults() {
        Map<String, String> attributes = mapper.toInitialAttributes("PARTICIPANT", "FOR", 180);

        assertThat(attributes).containsExactlyInAnyOrderEntriesOf(Map.of(
                "cz.v", "1",
                "cz.role", "PARTICIPANT",
                "cz.side", "FOR",
                "cz.mic", "REVOKED",
                "cz.hand", "0",
                "cz.budget", "180",
                "cz.budgetLeft", "180"
        ));
        assertThat(attributes).doesNotContainKeys("cz.micBy", "cz.micAt", "cz.handAt", "cz.track");
    }

    @Test
    void toInitialAttributes_customBudgetEqualsBudgetLeft() {
        Map<String, String> attributes = mapper.toInitialAttributes("MODERATOR", "AGAINST", 300);

        assertThat(attributes).containsExactlyInAnyOrderEntriesOf(Map.of(
                "cz.v", "1",
                "cz.role", "MODERATOR",
                "cz.side", "AGAINST",
                "cz.mic", "REVOKED",
                "cz.hand", "0",
                "cz.budget", "300",
                "cz.budgetLeft", "300"
        ));
    }
}
