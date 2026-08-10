package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class EmbeddingDimensionValidatorTest {
    @Test
    void acceptsOnlySchemaDimension() {
        assertThatCode(() -> EmbeddingDimensionValidator.validate(768)).doesNotThrowAnyException();
        assertThatThrownBy(() -> EmbeddingDimensionValidator.validate(1536))
                .isInstanceOf(EmbeddingConfigurationException.class)
                .hasMessageContaining("768");
    }
}
