package com.founder.debateapp.service.query;

import com.founder.debateapp.dto.response.debate.TagResponse;
import com.founder.debateapp.repository.debate.TagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TagQueryService {

    private final TagRepository tagRepository;

    public List<TagResponse> listTags() {
        return tagRepository.findAllByOrderByNameAsc().stream()
                .map(tag -> TagResponse.builder()
                        .name(tag.getName())
                        .debateCount(tag.getUsageCount())
                        .build())
                .toList();
    }
}
