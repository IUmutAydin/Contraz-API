package com.founder.fileservice.dto.response.club;

import lombok.Builder;

@Builder
public record ClubBannerUploadResponse(Integer id, String uploadUrl) {}
