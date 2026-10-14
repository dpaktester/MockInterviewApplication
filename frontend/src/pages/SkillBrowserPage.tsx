import { useState } from 'react';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import {
  listSkillCategories,
  searchSkills,
  searchTechnologies,
} from '../services/catalogService';
import { errorMessage } from '../utils/errors';

/**
 * The technology and skill browser.
 *
 * Selecting a skill reveals the technologies mapped to it, which is the
 * relationship candidates actually ask about ("is Spring Boot the same as
 * Java here?") and the one the selection engine uses.
 */
export default function SkillBrowserPage() {
  const [search, setSearch] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [skillId, setSkillId] = useState<string | null>(null);
  const [page, setPage] = useState(0);

  const categories = useQuery({
    queryKey: ['catalog', 'skill-categories'],
    queryFn: () => listSkillCategories(),
  });

  const skills = useQuery({
    queryKey: ['catalog', 'skills', search, categoryId, page],
    queryFn: () =>
      searchSkills({
        page,
        size: 20,
        ...(search ? { search } : {}),
        ...(categoryId ? { categoryId } : {}),
      }),
    placeholderData: keepPreviousData,
  });

  const technologies = useQuery({
    queryKey: ['catalog', 'technologies', skillId],
    queryFn: () => searchTechnologies({ skillId: skillId!, size: 50 }),
    enabled: skillId != null,
  });

  return (
    <section className="nrp-page nrp-stack">
      <h1>Skills and technologies</h1>

      <div className="nrp-grid">
        <div className="nrp-field">
          <label htmlFor="skill-search">Search</label>
          <input
            id="skill-search"
            className="nrp-input"
            value={search}
            onChange={(event) => {
              setSearch(event.target.value);
              setPage(0);
            }}
            placeholder="React, Kafka, system design…"
          />
        </div>
        <div className="nrp-field">
          <label htmlFor="skill-category">Category</label>
          <select
            id="skill-category"
            className="nrp-select"
            value={categoryId}
            onChange={(event) => {
              setCategoryId(event.target.value);
              setPage(0);
            }}
          >
            <option value="">All categories</option>
            {(categories.data ?? []).map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      {skills.isLoading ? <Spinner label="Loading skills" /> : null}
      {skills.isError ? <Alert tone="error">{errorMessage(skills.error)}</Alert> : null}

      {skills.data && skills.data.content.length === 0 ? (
        <Alert tone="info">
          Nothing matches that search. Try a broader term — the catalog also
          resolves common aliases.
        </Alert>
      ) : null}

      {skills.data && skills.data.content.length > 0 ? (
        <>
          <table className="nrp-table">
            <caption className="nrp-visually-hidden">Catalog skills</caption>
            <thead>
              <tr>
                <th scope="col">Skill</th>
                <th scope="col">Code</th>
                <th scope="col">Description</th>
                <th scope="col">
                  <span className="nrp-visually-hidden">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {skills.data.content.map((skill) => (
                <tr key={skill.id}>
                  <th scope="row">{skill.name}</th>
                  <td>{skill.code}</td>
                  <td>{skill.description ?? '—'}</td>
                  <td>
                    <button
                      type="button"
                      className="nrp-button nrp-button--secondary"
                      onClick={() => setSkillId(skill.id)}
                    >
                      Technologies
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          <div className="nrp-actions">
            <button
              type="button"
              className="nrp-button nrp-button--secondary"
              disabled={skills.data.first}
              onClick={() => setPage((current) => Math.max(0, current - 1))}
            >
              Previous
            </button>
            <span className="nrp-text-muted">
              Page {skills.data.page + 1} of {Math.max(1, skills.data.totalPages)}
            </span>
            <button
              type="button"
              className="nrp-button nrp-button--secondary"
              disabled={skills.data.last}
              onClick={() => setPage((current) => current + 1)}
            >
              Next
            </button>
          </div>
        </>
      ) : null}

      {skillId ? (
        <div className="nrp-card nrp-stack">
          <h2>Technologies</h2>
          {technologies.isLoading ? <Spinner label="Loading technologies" /> : null}
          {technologies.data && technologies.data.content.length === 0 ? (
            <p className="nrp-text-muted">
              No technologies are mapped to this skill yet.
            </p>
          ) : null}
          <ul>
            {(technologies.data?.content ?? []).map((technology) => (
              <li key={technology.id}>
                <strong>{technology.name}</strong>
                {technology.description ? ` — ${technology.description}` : ''}
              </li>
            ))}
          </ul>
        </div>
      ) : null}
    </section>
  );
}
