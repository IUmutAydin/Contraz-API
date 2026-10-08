package com.founder.debateservice.service.core.tag;

import com.founder.debateservice.dto.response.debate.TagResponse;
import com.founder.debateservice.repository.debate.TagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TagService {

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
