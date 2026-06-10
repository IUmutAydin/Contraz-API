package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.response.debate.TagResponse;
import com.founder.debateapp.entity.debate.Tag;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.service.query.TagQueryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TagQueryServiceTest {

    @Mock
    private TagRepository tagRepository;

    @InjectMocks
    private TagQueryService tagQueryService;

    @Test
    void listTags_tagsExist_shouldReturnTagsOrderedByName() {
        var tagB = Tag.builder().id(2).name("Beta").usageCount(3).build();
        var tagA = Tag.builder().id(1).name("Alpha").usageCount(5).build();
        var tagC = Tag.builder().id(3).name("Gamma").usageCount(1).build();
        when(tagRepository.findAllByOrderByNameAsc()).thenReturn(List.of(tagA, tagB, tagC));

        var result = tagQueryService.listTags();

        assertThat(result).hasSize(3);
        assertThat(result.get(0).name()).isEqualTo("Alpha");
        assertThat(result.get(0).debateCount()).isEqualTo(5);
        assertThat(result.get(1).name()).isEqualTo("Beta");
        assertThat(result.get(1).debateCount()).isEqualTo(3);
        assertThat(result.get(2).name()).isEqualTo("Gamma");
        assertThat(result.get(2).debateCount()).isEqualTo(1);
        verify(tagRepository).findAllByOrderByNameAsc();
    }

    @Test
    void listTags_noTags_shouldReturnEmptyList() {
        when(tagRepository.findAllByOrderByNameAsc()).thenReturn(List.of());

        var result = tagQueryService.listTags();

        assertThat(result).isEmpty();
        verify(tagRepository).findAllByOrderByNameAsc();
    }

    @Test
    void listTags_singleTag_shouldReturnSingleResponse() {
        var tag = Tag.builder().id(1).name("Technology").usageCount(10).build();
        when(tagRepository.findAllByOrderByNameAsc()).thenReturn(List.of(tag));

        var result = tagQueryService.listTags();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Technology");
        assertThat(result.get(0).debateCount()).isEqualTo(10);
    }

    @Test
    void listTags_usageCountZero_shouldPropagateZero() {
        var tag = Tag.builder().id(1).name("NewTag").usageCount(0).build();
        when(tagRepository.findAllByOrderByNameAsc()).thenReturn(List.of(tag));

        var result = tagQueryService.listTags();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).debateCount()).isEqualTo(0);
    }
}
