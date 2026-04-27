package com.citizenconnect.backend.dto.issue;

import com.citizenconnect.backend.entity.IssueStatus;

public record IssueMapPoint(
        Long id,
        String title,
        String category,
        String location,
        Double latitude,
        Double longitude,
        IssueStatus status,
        Integer upvotes
) {
}
