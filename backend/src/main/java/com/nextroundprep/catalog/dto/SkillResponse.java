package com.nextroundprep.catalog.dto;

import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

@Schema(description = "A competency the platform can assess")
public record SkillResponse(
        UUID id,
        UUID categoryId,
        String categoryCode,
        String categoryName,
        String code,
        String name,
        String description,
        int targetQuestionCount,
        int displayOrder,
        boolean active,
        List<String> aliases) {

    /** Summary projection: does not touch the lazy alias collection. */
    public static SkillResponse from(Skill entity) {
        return build(entity, List.of());
    }

    /**
     * Detail projection including aliases.
     *
     * <p>Separate from {@link #from} so a page of skills cannot accidentally
     * trigger one alias query per row.
     */
    public static SkillResponse withAliases(Skill entity) {
        return build(entity, entity.getAliases().stream().map(SkillAlias::getAlias).sorted().toList());
    }

    private static SkillResponse build(Skill entity, List<String> aliases) {
        return new SkillResponse(
                entity.getId(),
                entity.getCategory().getId(),
                entity.getCategory().getCode(),
                entity.getCategory().getName(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getTargetQuestionCount(),
                entity.getDisplayOrder(),
                entity.isActive(),
                aliases);
    }
}
