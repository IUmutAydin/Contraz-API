package com.founder.debateservice.service.redis;

import com.founder.debateservice.exception.error.reaction.ReactionException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.properties.ReactionProperties;
import com.ibm.icu.text.BreakIterator;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ReactionEmojiValidator {

    private static final int MAX_UTF8_BYTES = 32;
    private static final int MAX_CODE_POINTS = 8;
    private static final int ZERO_WIDTH_JOINER = 0x200D;
    private static final int VARIATION_SELECTOR_16 = 0xFE0F;
    private static final int STATE_VALUE_SEPARATOR = 0x7C;

    private final ReactionProperties reactionProperties;

    @PostConstruct
    public void validatePopularEmojis() {
        var normalized = new LinkedHashSet<String>();
        for (String emoji : reactionProperties.getPopular()) {
            try {
                normalized.add(normalize(emoji));
            } catch (ReactionException e) {
                throw new IllegalStateException("Invalid emoji in reactions.popular list: " + emoji, e);
            }
        }
        reactionProperties.setPopular(List.copyOf(normalized));
    }

    public String normalize(String type) {
        if (type == null || type.isBlank()) {
            throw new ReactionException(BusinessErrorCodes.REACTION_TYPE_INVALID);
        }
        var normalized = Normalizer.normalize(type, Normalizer.Form.NFC);
        if (normalized.getBytes(StandardCharsets.UTF_8).length > MAX_UTF8_BYTES) {
            throw new ReactionException(BusinessErrorCodes.REACTION_TYPE_INVALID);
        }
        if (normalized.codePointCount(0, normalized.length()) > MAX_CODE_POINTS) {
            throw new ReactionException(BusinessErrorCodes.REACTION_TYPE_INVALID);
        }
        rejectDisallowedCategories(normalized);
        var stripped = normalized.replace("\uFE0F", "");
        if (countNonSpacingMarks(stripped) >= 2) {
            throw new ReactionException(BusinessErrorCodes.REACTION_TYPE_INVALID);
        }
        if (graphemeClusterCount(stripped) != 1) {
            throw new ReactionException(BusinessErrorCodes.REACTION_TYPE_INVALID);
        }
        return stripped;
    }

    private void rejectDisallowedCategories(String input) {
        for (int i = 0; i < input.length(); ) {
            int codePoint = input.codePointAt(i);
            int type = Character.getType(codePoint);
            if (codePoint == STATE_VALUE_SEPARATOR) {
                throw new ReactionException(BusinessErrorCodes.REACTION_TYPE_INVALID);
            }
            if (type == Character.FORMAT && codePoint != ZERO_WIDTH_JOINER) {
                throw new ReactionException(BusinessErrorCodes.REACTION_TYPE_INVALID);
            }
            if (type == Character.CONTROL || type == Character.PRIVATE_USE) {
                throw new ReactionException(BusinessErrorCodes.REACTION_TYPE_INVALID);
            }
            i += Character.charCount(codePoint);
        }
    }

    private int countNonSpacingMarks(String input) {
        int count = 0;
        for (int i = 0; i < input.length(); ) {
            int codePoint = input.codePointAt(i);
            if (Character.getType(codePoint) == Character.NON_SPACING_MARK) {
                count++;
            }
            i += Character.charCount(codePoint);
        }
        return count;
    }

    private int graphemeClusterCount(String input) {
        var iterator = BreakIterator.getCharacterInstance();
        iterator.setText(input);
        int count = 0;
        for (int boundary = iterator.next(); boundary != BreakIterator.DONE; boundary = iterator.next()) {
            count++;
        }
        return count;
    }
}
