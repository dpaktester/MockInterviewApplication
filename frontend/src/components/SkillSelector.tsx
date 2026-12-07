import { useMemo, useState } from 'react';
import { useSkillCategories, useSkills } from '../hooks/useCatalog';
import Spinner from './Spinner';
import type { CandidateSkillInput, ProficiencyLevel } from '../types/api';

const PROFICIENCIES: ProficiencyLevel[] = [
  'BEGINNER',
  'INTERMEDIATE',
  'ADVANCED',
  'EXPERT',
];

export interface SkillSelectorProps {
  value: CandidateSkillInput[];
  onChange(next: CandidateSkillInput[]): void;
  /** Guard rail matching the backend's `@Size(max = 200)` on the list. */
  max?: number;
}

/**
 * Pick skills from the catalog and say how good you are at each.
 *
 * Skills are chosen from the catalog rather than typed free-hand because the
 * selection engine matches on skill *ids*; a typo in a free-text field would
 * silently produce an interview with nothing in it. Searching goes through
 * `/catalog/skills`, which matches aliases too, so "JS" finds JavaScript.
 */
export default function SkillSelector({
  value,
  onChange,
  max = 200,
}: SkillSelectorProps) {
  const [categoryId, setCategoryId] = useState('');
  const [search, setSearch] = useState('');

  const categories = useSkillCategories();
  const skills = useSkills(categoryId || undefined, search || undefined);

  const selectedIds = useMemo(
    () => new Set(value.map((entry) => entry.skillId)),
    [value],
  );

  const catalogById = useMemo(() => {
    const map = new Map<string, { name: string; categoryName: string }>();
    for (const skill of skills.data?.content ?? []) {
      map.set(skill.id, { name: skill.name, categoryName: skill.categoryName });
    }
    return map;
  }, [skills.data]);

  const addSkill = (skillId: string) => {
    if (!skillId || selectedIds.has(skillId) || value.length >= max) {
      return;
    }
    onChange([
      ...value,
      { skillId, proficiency: 'INTERMEDIATE', yearsExperience: null, focus: false },
    ]);
  };

  const updateSkill = (skillId: string, patch: Partial<CandidateSkillInput>) => {
    onChange(
      value.map((entry) =>
        entry.skillId === skillId ? { ...entry, ...patch } : entry,
      ),
    );
  };

  const removeSkill = (skillId: string) => {
    onChange(value.filter((entry) => entry.skillId !== skillId));
  };

  return (
    <fieldset className="nrp-fieldset">
      <legend>Your skills</legend>
      <p className="nrp-field__hint">
        Mark the ones you want to be interviewed on as a focus area. The
        selection engine weights focus skills more heavily.
      </p>

      <div className="nrp-row">
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="skill-category">
            Category
          </label>
          <select
            id="skill-category"
            className="nrp-select"
            value={categoryId}
            onChange={(event) => setCategoryId(event.target.value)}
          >
            <option value="">All categories</option>
            {(categories.data ?? []).map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </div>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="skill-search">
            Search
          </label>
          <input
            id="skill-search"
            className="nrp-input"
            type="search"
            placeholder="e.g. Spring, SQL, Selenium"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </div>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="skill-add">
            Add a skill
          </label>
          <select
            id="skill-add"
            className="nrp-select"
            value=""
            disabled={skills.isLoading || value.length >= max}
            onChange={(event) => addSkill(event.target.value)}
          >
            <option value="">Choose…</option>
            {(skills.data?.content ?? [])
              .filter((skill) => !selectedIds.has(skill.id))
              .map((skill) => (
                <option key={skill.id} value={skill.id}>
                  {skill.name} ({skill.categoryName})
                </option>
              ))}
          </select>
        </div>
      </div>

      {skills.isLoading ? <Spinner label="Loading the skills catalog…" /> : null}

      {value.length === 0 ? (
        <p className="nrp-text-muted">No skills selected yet.</p>
      ) : (
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">Selected skills</caption>
          <thead>
            <tr>
              <th scope="col">Skill</th>
              <th scope="col">Proficiency</th>
              <th scope="col">Years</th>
              <th scope="col">Focus</th>
              <th scope="col">
                <span className="nrp-visually-hidden">Actions</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {value.map((entry) => {
              const known = catalogById.get(entry.skillId);
              return (
                <tr key={entry.skillId}>
                  <th scope="row">{known?.name ?? entry.skillId}</th>
                  <td>
                    <label
                      className="nrp-visually-hidden"
                      htmlFor={`proficiency-${entry.skillId}`}
                    >
                      Proficiency for {known?.name ?? 'this skill'}
                    </label>
                    <select
                      id={`proficiency-${entry.skillId}`}
                      className="nrp-select"
                      value={entry.proficiency}
                      onChange={(event) =>
                        updateSkill(entry.skillId, {
                          proficiency: event.target.value as ProficiencyLevel,
                        })
                      }
                    >
                      {PROFICIENCIES.map((level) => (
                        <option key={level} value={level}>
                          {level.charAt(0) + level.slice(1).toLowerCase()}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <label
                      className="nrp-visually-hidden"
                      htmlFor={`years-${entry.skillId}`}
                    >
                      Years of experience with {known?.name ?? 'this skill'}
                    </label>
                    <input
                      id={`years-${entry.skillId}`}
                      className="nrp-input nrp-input--compact"
                      type="number"
                      min={0}
                      max={60}
                      step={0.5}
                      value={entry.yearsExperience ?? ''}
                      onChange={(event) =>
                        updateSkill(entry.skillId, {
                          yearsExperience:
                            event.target.value === ''
                              ? null
                              : Number(event.target.value),
                        })
                      }
                    />
                  </td>
                  <td>
                    <label
                      className="nrp-visually-hidden"
                      htmlFor={`focus-${entry.skillId}`}
                    >
                      Focus on {known?.name ?? 'this skill'}
                    </label>
                    <input
                      id={`focus-${entry.skillId}`}
                      type="checkbox"
                      checked={entry.focus ?? false}
                      onChange={(event) =>
                        updateSkill(entry.skillId, { focus: event.target.checked })
                      }
                    />
                  </td>
                  <td>
                    <button
                      type="button"
                      className="nrp-button nrp-button--secondary"
                      onClick={() => removeSkill(entry.skillId)}
                    >
                      Remove
                      <span className="nrp-visually-hidden">
                        {' '}
                        {known?.name ?? 'skill'}
                      </span>
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      )}
    </fieldset>
  );
}
