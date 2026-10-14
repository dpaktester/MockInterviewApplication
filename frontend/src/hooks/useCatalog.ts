import { useQuery } from '@tanstack/react-query';
import {
  listExperienceBands,
  listJobFamilies,
  listSkillCategories,
  searchJobRoles,
  searchSkills,
} from '../services/catalogService';

/**
 * Catalog queries.
 *
 * The catalog changes rarely — it is reference data an administrator edits —
 * so these are cached for the session rather than refetched per page. The
 * shared key prefix lets a catalog edit invalidate all of it at once.
 */

const CATALOG_STALE_TIME = 10 * 60 * 1000;

export const catalogKeys = {
  all: ['catalog'] as const,
  jobFamilies: () => [...catalogKeys.all, 'job-families'] as const,
  jobRoles: (jobFamilyId?: string, search?: string) =>
    [...catalogKeys.all, 'job-roles', jobFamilyId ?? null, search ?? ''] as const,
  skillCategories: () => [...catalogKeys.all, 'skill-categories'] as const,
  skills: (categoryId?: string, search?: string) =>
    [...catalogKeys.all, 'skills', categoryId ?? null, search ?? ''] as const,
  experienceBands: () => [...catalogKeys.all, 'experience-bands'] as const,
};

export function useJobFamilies() {
  return useQuery({
    queryKey: catalogKeys.jobFamilies(),
    queryFn: () => listJobFamilies(),
    staleTime: CATALOG_STALE_TIME,
  });
}

export function useJobRoles(jobFamilyId?: string, search?: string) {
  return useQuery({
    queryKey: catalogKeys.jobRoles(jobFamilyId, search),
    // 200 covers the 53 seeded roles in one request, so the role picker never
    // has to paginate.
    queryFn: () => searchJobRoles({ jobFamilyId, search, size: 200 }),
    staleTime: CATALOG_STALE_TIME,
  });
}

export function useSkillCategories() {
  return useQuery({
    queryKey: catalogKeys.skillCategories(),
    queryFn: () => listSkillCategories(),
    staleTime: CATALOG_STALE_TIME,
  });
}

export function useSkills(categoryId?: string, search?: string) {
  return useQuery({
    queryKey: catalogKeys.skills(categoryId, search),
    queryFn: () => searchSkills({ categoryId, search, size: 300 }),
    staleTime: CATALOG_STALE_TIME,
  });
}

export function useExperienceBands() {
  return useQuery({
    queryKey: catalogKeys.experienceBands(),
    queryFn: () => listExperienceBands(),
    staleTime: CATALOG_STALE_TIME,
  });
}
