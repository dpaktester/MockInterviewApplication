import { get } from './apiClient';
import type {
  ExperienceBand,
  JobFamily,
  JobRole,
  Page,
  RoleSkillRequirement,
  Skill,
  SkillCategory,
  Technology,
} from '../types/api';

/**
 * Read access to the reference catalog.
 *
 * Only the read side lives here. Creating and editing catalog rows is an
 * administrator operation and is kept in `adminService` so that nothing a
 * candidate-facing page imports can mutate the taxonomy.
 */

export interface PageQuery {
  page?: number;
  size?: number;
  sort?: string[];
  search?: string;
  activeOnly?: boolean;
}

/**
 * Spring splits a single `sort=a,b` parameter on the comma, which silently
 * turns one sort key into two. Every list endpoint therefore takes repeated
 * `sort` parameters; the shared Axios client serializes arrays as repeated keys.
 */
function params(query: PageQuery, extra: Record<string, unknown> = {}) {
  return {
    params: {
      page: query.page,
      size: query.size,
      sort: query.sort,
      search: query.search || undefined,
      activeOnly: query.activeOnly,
      ...extra,
    },
  };
}

export function listJobFamilies(activeOnly = true): Promise<JobFamily[]> {
  return get<JobFamily[]>('/catalog/job-families', { params: { activeOnly } });
}

export function searchJobRoles(
  query: PageQuery & { jobFamilyId?: string } = {},
): Promise<Page<JobRole>> {
  const { jobFamilyId, ...rest } = query;
  return get<Page<JobRole>>('/catalog/job-roles', params(rest, { jobFamilyId }));
}

export function getJobRole(id: string): Promise<JobRole> {
  return get<JobRole>(`/catalog/job-roles/${id}`);
}

export function listRoleSkillRequirements(
  jobRoleId: string,
): Promise<RoleSkillRequirement[]> {
  return get<RoleSkillRequirement[]>(`/catalog/job-roles/${jobRoleId}/skills`);
}

export function listSkillCategories(activeOnly = true): Promise<SkillCategory[]> {
  return get<SkillCategory[]>('/catalog/skill-categories', {
    params: { activeOnly },
  });
}

export function searchSkills(
  query: PageQuery & { categoryId?: string } = {},
): Promise<Page<Skill>> {
  const { categoryId, ...rest } = query;
  return get<Page<Skill>>('/catalog/skills', params(rest, { categoryId }));
}

/** Resolve a free-text token (including aliases) to candidate skills. */
export function resolveSkill(token: string): Promise<Skill[]> {
  return get<Skill[]>('/catalog/skills/resolve', { params: { token } });
}

export function searchTechnologies(
  query: PageQuery & { skillId?: string } = {},
): Promise<Page<Technology>> {
  const { skillId, ...rest } = query;
  return get<Page<Technology>>('/catalog/technologies', params(rest, { skillId }));
}

export function listExperienceBands(activeOnly = true): Promise<ExperienceBand[]> {
  return get<ExperienceBand[]>('/catalog/experience-bands', {
    params: { activeOnly },
  });
}

/** The band a given total months of experience falls into, if any. */
export function resolveExperienceBand(
  totalMonths: number,
): Promise<ExperienceBand | null> {
  return get<ExperienceBand | null>('/catalog/experience-bands/resolve', {
    params: { totalMonths },
  });
}
