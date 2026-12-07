package com.nextroundprep.document.dto;

import java.util.List;
import java.util.UUID;

/**
 * The candidate's decision on the parser's proposals.
 *
 * <p>Confirmations and rejections are sent together in one request so the
 * wizard step is a single atomic save; a half-applied set would leave the
 * candidate unsure what the interview will actually cover.
 *
 * <p>Either list may be empty — rejecting every proposal is a legitimate
 * answer — but sending two empty lists is not, because that is an accidental
 * no-op rather than a decision.
 */
public record ConfirmSkillsRequest(List<UUID> confirmedIds, List<UUID> rejectedIds) {

    public List<UUID> confirmedOrEmpty() {
        return confirmedIds == null ? List.of() : confirmedIds;
    }

    public List<UUID> rejectedOrEmpty() {
        return rejectedIds == null ? List.of() : rejectedIds;
    }
}
