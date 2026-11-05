package com.founder.debateservice.unit.properties;

import com.founder.debateservice.properties.ReactionProperties;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

class ReactionPropertiesTest {

    private static void invokeMaxCountCellsValidation(ReactionProperties properties) {
        try {
            var method = ReactionProperties.class.getDeclaredMethod("validateMaxCountCells");
            method.setAccessible(true);
            method.invoke(properties);
        } catch (InvocationTargetException e) {
            throw (RuntimeException) e.getCause();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void defaultMaxCountCells_shouldPassValidation() {
        var properties = new ReactionProperties();

        assertThat(properties.getMaxCountCells()).isEqualTo(4096);
        assertThatCode(() -> invokeMaxCountCellsValidation(properties)).doesNotThrowAnyException();
    }

    @Test
    void maxCountCellsOne_shouldPassValidation() {
        var properties = new ReactionProperties();
        properties.setMaxCountCells(1);

        assertThatCode(() -> invokeMaxCountCellsValidation(properties)).doesNotThrowAnyException();
    }

    @Test
    void maxCountCellsZero_shouldFailFast() {
        var properties = new ReactionProperties();
        properties.setMaxCountCells(0);

        assertThatThrownBy(() -> invokeMaxCountCellsValidation(properties))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void maxCountCellsNegative_shouldFailFast() {
        var properties = new ReactionProperties();
        properties.setMaxCountCells(-5);

        assertThatThrownBy(() -> invokeMaxCountCellsValidation(properties))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void defaultPopularList_shouldContainSevenVariationSelectorFreeEmojis() {
        var properties = new ReactionProperties();

        assertThat(properties.getPopular()).hasSize(7);
        assertThat(properties.getPopular()).noneMatch(emoji -> emoji.contains("\uFE0F"));
    }
}
