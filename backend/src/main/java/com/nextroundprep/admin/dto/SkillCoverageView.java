package com.nextroundprep.admin.dto;

/** Approved-question coverage for one skill, worst first on the dashboard. */
public record SkillCoverageView(String skillCode, String skillName, long approvedQuestions) {}
