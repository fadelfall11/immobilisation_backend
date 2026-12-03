package com.antlantconsult.immobilisation_backend.dto;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PagedResponseTest {
    @Test
    void fromPageIncludesContentAndPaginationMetadata() {
        PagedResponse<String> response = PagedResponse.from(
                new PageImpl<>(List.of("second-page"), PageRequest.of(1, 1), 2));

        assertThat(response.getContent()).containsExactly("second-page");
        assertThat(response.getPage()).isEqualTo(1);
        assertThat(response.getSize()).isEqualTo(1);
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(response.getTotalPages()).isEqualTo(2);
        assertThat(response.isFirst()).isFalse();
        assertThat(response.isLast()).isTrue();
    }
}
