package com.founder.debateservice.unit.service;

import com.founder.debateservice.exception.error.reaction.ReactionException;
import com.founder.debateservice.properties.ReactionProperties;
import com.founder.debateservice.service.redis.ReactionEmojiValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReactionEmojiValidatorTest {

    private static final String FIRE = "\uD83D\uDD25";
    private static final String HEART = "\u2764";
    private static final String HEART_WITH_VS16 = "\u2764\uFE0F";
    private static final String THUMBS_UP = "\uD83D\uDC4D";
    private static final String THUMBS_UP_DARK_SKIN = "\uD83D\uDC4D\uD83C\uDFFF";
    private static final String FAMILY = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66";
    private static final String KEYCAP_ONE = "1\uFE0F\u20E3";
    private static final String FLAG_TR = "\uD83C\uDDF9\uD83C\uDDF7";
    private static final String UNICORN = "\uD83E\uDD84";
    private static final String UNICODE_16_EMOJI = "\uD83E\uDEE9";

    private ReactionProperties properties;
    private ReactionEmojiValidator validator;

    @BeforeEach
    void setUp() {
        properties = new ReactionProperties();
        validator = new ReactionEmojiValidator(properties);
    }

    @Test
    void normalize_singleEmoji_shouldReturnUnchanged() {
        assertThat(validator.normalize(FIRE)).isEqualTo(FIRE);
    }

    @Test
    void normalize_singleLetter_shouldAccept() {
        assertThat(validator.normalize("a")).isEqualTo("a");
    }

    @Test
    void normalize_zwjFamily_shouldAcceptSingleGrapheme() {
        var result = validator.normalize(FAMILY);

        assertThat(result).isEqualTo(FAMILY);
        assertThat(result.codePointCount(0, result.length())).isEqualTo(7);
    }

    @Test
    void normalize_keycap_shouldStripVariationSelector() {
        var result = validator.normalize(KEYCAP_ONE);

        assertThat(result).isEqualTo("1\u20E3");
        assertThat(result).doesNotContain("\uFE0F");
    }

    @Test
    void normalize_regionalIndicatorFlag_shouldAccept() {
        assertThat(validator.normalize(FLAG_TR)).isEqualTo(FLAG_TR);
    }

    @Test
    void normalize_skinToneModifier_shouldAccept() {
        assertThat(validator.normalize(THUMBS_UP_DARK_SKIN)).isEqualTo(THUMBS_UP_DARK_SKIN);
        assertThat(validator.normalize(THUMBS_UP)).isEqualTo(THUMBS_UP);
    }

    @Test
    void normalize_nfcExpandingCharacter_shouldAcceptNormalizedForm() {
        var result = validator.normalize("\u0958");

        assertThat(result).isEqualTo("\u0915\u093C");
        assertThat(result.codePointCount(0, result.length())).isEqualTo(2);
    }

    @Test
    void normalize_variationSelectorSixteen_shouldStripToBareEmoji() {
        assertThat(validator.normalize(HEART_WITH_VS16)).isEqualTo(HEART);
    }

    @Test
    void normalize_alreadyNormalizedValue_shouldBeIdempotent() {
        var once = validator.normalize(HEART_WITH_VS16);

        assertThat(validator.normalize(once)).isEqualTo(once);
    }

    @Test
    void normalize_unicodeSixteenEmoji_shouldNotBeRejected() {
        assertThat(validator.normalize(UNICODE_16_EMOJI)).isEqualTo(UNICODE_16_EMOJI);
    }

    @Test
    void normalize_twoEmojiSequence_shouldReject() {
        assertThatThrownBy(() -> validator.normalize(FIRE + THUMBS_UP))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_tooManyCodePoints_shouldReject() {
        assertThatThrownBy(() -> validator.normalize(FIRE.repeat(9)))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_oversizedSequence_shouldReject() {
        assertThatThrownBy(() -> validator.normalize(FAMILY + FAMILY))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_stateValueSeparator_shouldReject() {
        assertThatThrownBy(() -> validator.normalize("|"))
                .isInstanceOf(ReactionException.class);
        assertThatThrownBy(() -> validator.normalize(FIRE + "|" + FIRE))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_privateUseCharacter_shouldReject() {
        assertThatThrownBy(() -> validator.normalize("\uE000"))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_controlCharacter_shouldReject() {
        assertThatThrownBy(() -> validator.normalize("\u0007"))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_bidiOverride_shouldReject() {
        assertThatThrownBy(() -> validator.normalize("\u202E"))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_zeroWidthSpace_shouldReject() {
        assertThatThrownBy(() -> validator.normalize("\u200B"))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_nonConsecutiveMarksJoinedByZwj_shouldReject() {
        assertThatThrownBy(() -> validator.normalize("a\u200D\u0301\u200D\u0308"))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_blankInput_shouldReject() {
        assertThatThrownBy(() -> validator.normalize(null))
                .isInstanceOf(ReactionException.class);
        assertThatThrownBy(() -> validator.normalize(""))
                .isInstanceOf(ReactionException.class);
        assertThatThrownBy(() -> validator.normalize("   "))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void normalize_unicornEmoji_shouldAccept() {
        assertThat(validator.normalize(UNICORN)).isEqualTo(UNICORN);
    }

    @Test
    void validatePopularEmojis_defaultList_shouldRemainUnchanged() {
        var before = List.copyOf(properties.getPopular());

        validator.validatePopularEmojis();

        assertThat(properties.getPopular()).isEqualTo(before);
        assertThat(properties.getPopular()).hasSize(7);
    }

    @Test
    void validatePopularEmojis_variationSelectorEntry_shouldBeStripped() {
        properties.setPopular(List.of(FIRE, HEART_WITH_VS16));

        validator.validatePopularEmojis();

        assertThat(properties.getPopular()).containsExactly(FIRE, HEART);
    }

    @Test
    void validatePopularEmojis_duplicateAfterNormalization_shouldBeDeduped() {
        properties.setPopular(List.of(HEART, HEART_WITH_VS16));

        validator.validatePopularEmojis();

        assertThat(properties.getPopular()).containsExactly(HEART);
    }

    @Test
    void validatePopularEmojis_invalidEntry_shouldFailFast() {
        properties.setPopular(List.of(FIRE, FIRE + THUMBS_UP));

        assertThatThrownBy(() -> validator.validatePopularEmojis())
                .isInstanceOf(IllegalStateException.class)
                .hasCauseInstanceOf(ReactionException.class);
    }

    @Test
    void validatePopularEmojis_blankEntry_shouldFailFast() {
        properties.setPopular(List.of(FIRE, " "));

        assertThatThrownBy(() -> validator.validatePopularEmojis())
                .isInstanceOf(IllegalStateException.class)
                .hasCauseInstanceOf(ReactionException.class);
    }
}
