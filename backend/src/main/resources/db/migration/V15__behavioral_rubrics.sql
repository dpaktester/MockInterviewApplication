-- ===========================================================================
-- V15: Reference data - behavioral evaluation rubrics.
-- ---------------------------------------------------------------------------
-- Behavioral and situational answers cannot be auto-scored (spec 9 and 11):
-- a reviewer marks them against a rubric. Without rubrics the reviewer screen
-- has nothing to mark against, so these are reference data rather than demo
-- data and ship to production with the schema.
--
-- Scale
--   Every rubric is marked out of 5. One shared scale means a reviewer learns
--   the anchors once, and competency scores stay comparable across a report.
--
-- criteria_json
--   A JSON array of level descriptors, rendered in the reviewer UI as the
--   anchors for each point on the scale. Stored as TEXT, as all JSON payloads
--   are in this schema, so the DDL stays portable.
--
-- The descriptors describe OBSERVABLE behaviour in the answer, not inferred
-- personality. A reviewer should be able to point at the transcript for the
-- level they chose, which is what makes two reviewers agree.
-- ===========================================================================

INSERT INTO behavioral_rubrics (code, competency, name, description, max_score, criteria_json)
SELECT v.code, v.competency, v.name, v.description, 5.00, v.criteria_json
FROM (VALUES
    ('STAR_STRUCTURE', 'Communication', 'Situation, Task, Action, Result',
     'Whether the answer tells a complete, ordered story rather than a general opinion.',
     '[{"score":1,"label":"No structure","descriptor":"Generalities only; no specific incident is described."},'
     || '{"score":2,"label":"Situation only","descriptor":"Sets a scene but never says what they personally did."},'
     || '{"score":3,"label":"Partial","descriptor":"Situation and action are clear; the result is vague or missing."},'
     || '{"score":4,"label":"Complete","descriptor":"All four elements present and in order."},'
     || '{"score":5,"label":"Complete and quantified","descriptor":"All four elements, with a measurable result and a reflection on what they would change."}]'),

    ('OWNERSHIP', 'Accountability', 'Ownership and Accountability',
     'Whether the candidate owns their part of the outcome, including the failures.',
     '[{"score":1,"label":"Deflects","descriptor":"Blame sits entirely with others or with circumstances."},'
     || '{"score":2,"label":"Passive","descriptor":"Describes events as happening to them; no decision of their own is named."},'
     || '{"score":3,"label":"Owns the task","descriptor":"Owns their assigned work but not the wider outcome."},'
     || '{"score":4,"label":"Owns the outcome","descriptor":"Takes responsibility for the result, including what went wrong."},'
     || '{"score":5,"label":"Owns and corrects","descriptor":"Owns the outcome, names the specific mistake, and describes the change they made so it would not recur."}]'),

    ('PROBLEM_SOLVING', 'Problem Solving', 'Structured Problem Solving',
     'Whether the approach was reasoned and evidence-led rather than trial and error.',
     '[{"score":1,"label":"Unstructured","descriptor":"Random changes until something worked."},'
     || '{"score":2,"label":"Guess-led","descriptor":"A single hypothesis, pursued without checking alternatives."},'
     || '{"score":3,"label":"Methodical","descriptor":"Narrows the problem systematically, though the evidence is thin."},'
     || '{"score":4,"label":"Evidence-led","descriptor":"Forms hypotheses and tests each against data before acting."},'
     || '{"score":5,"label":"Rigorous","descriptor":"Evidence-led, considers and rules out alternatives, and confirms the fix addressed the cause rather than the symptom."}]'),

    ('COLLABORATION', 'Teamwork', 'Collaboration and Influence',
     'How the candidate works through other people, including when they disagree.',
     '[{"score":1,"label":"Isolated","descriptor":"Worked alone; others appear only as obstacles."},'
     || '{"score":2,"label":"Compliant","descriptor":"Went along with the group without contributing a position."},'
     || '{"score":3,"label":"Cooperative","descriptor":"Worked with others effectively on an agreed plan."},'
     || '{"score":4,"label":"Influential","descriptor":"Changed a decision by making a case others accepted."},'
     || '{"score":5,"label":"Builds alignment","descriptor":"Surfaces disagreement early, seeks the other position on its merits, and reaches a decision the team owns."}]'),

    ('COMMUNICATION_CLARITY', 'Communication', 'Clarity and Audience Awareness',
     'Whether the explanation would land with the person it was aimed at.',
     '[{"score":1,"label":"Unclear","descriptor":"Rambling or contradictory; the listener would be lost."},'
     || '{"score":2,"label":"Jargon-bound","descriptor":"Technically accurate but pitched only at specialists."},'
     || '{"score":3,"label":"Clear","descriptor":"Understandable and ordered."},'
     || '{"score":4,"label":"Audience-aware","descriptor":"Pitched deliberately at the stated audience, with the right level of detail."},'
     || '{"score":5,"label":"Persuasive","descriptor":"Audience-aware, leads with the point, and checks understanding rather than assuming it."}]'),

    ('CONFLICT_HANDLING', 'Interpersonal', 'Handling Disagreement',
     'What the candidate does when a colleague or stakeholder disagrees with them.',
     '[{"score":1,"label":"Escalates or avoids","descriptor":"Either avoids the conversation or hands it straight to a manager."},'
     || '{"score":2,"label":"Positional","descriptor":"Restates their own position without engaging with the other."},'
     || '{"score":3,"label":"Negotiates","descriptor":"Reaches a workable compromise."},'
     || '{"score":4,"label":"Seeks the reason","descriptor":"Looks for why the other person holds their view and addresses that."},'
     || '{"score":5,"label":"Resolves and preserves","descriptor":"Separates the problem from the person, reaches a decision on the merits, and keeps the working relationship intact."}]'),

    ('LEARNING_AGILITY', 'Growth', 'Learning and Adaptability',
     'How the candidate responds to being wrong or to unfamiliar ground.',
     '[{"score":1,"label":"Defensive","descriptor":"Being wrong is reframed as someone else being unclear."},'
     || '{"score":2,"label":"Reactive","descriptor":"Learns only when forced to."},'
     || '{"score":3,"label":"Receptive","descriptor":"Accepts correction and acts on it."},'
     || '{"score":4,"label":"Deliberate","descriptor":"Seeks feedback and can name something specific it changed."},'
     || '{"score":5,"label":"Self-directed","descriptor":"Actively looks for the limits of their own knowledge and closes them before it costs the team."}]'),

    ('CUSTOMER_FOCUS', 'Delivery', 'Customer and Business Focus',
     'Whether decisions are connected to the effect on users or the business.',
     '[{"score":1,"label":"Absent","descriptor":"Purely technical framing; no user or business impact mentioned."},'
     || '{"score":2,"label":"Assumed","descriptor":"Claims impact without evidence for it."},'
     || '{"score":3,"label":"Considered","descriptor":"Names the affected users and what it meant for them."},'
     || '{"score":4,"label":"Prioritised","descriptor":"Traded technical preference against user impact explicitly."},'
     || '{"score":5,"label":"Measured","descriptor":"Defines the outcome in terms the business recognises and checks it afterwards."}]'),

    ('LEADERSHIP_JUDGMENT', 'Leadership', 'Leadership Judgment',
     'For lead and above: decision quality under incomplete information.',
     '[{"score":1,"label":"Avoids deciding","descriptor":"Defers every decision upward or waits for certainty."},'
     || '{"score":2,"label":"Decides blind","descriptor":"Decides quickly without establishing what is actually known."},'
     || '{"score":3,"label":"Sound","descriptor":"Makes a defensible call and explains the reasoning."},'
     || '{"score":4,"label":"Trade-off aware","descriptor":"Names what is being given up and why that is acceptable."},'
     || '{"score":5,"label":"Reversible-first","descriptor":"Distinguishes reversible from irreversible decisions, moves fast on the former, and buys information before the latter."}]'),

    ('INCIDENT_COMPOSURE', 'Operations', 'Composure Under Pressure',
     'For support, SRE and on-call roles: behaviour during a live incident.',
     '[{"score":1,"label":"Overwhelmed","descriptor":"No order of operations; actions are reactive."},'
     || '{"score":2,"label":"Fix-first","descriptor":"Starts changing things before establishing impact."},'
     || '{"score":3,"label":"Controlled","descriptor":"Establishes impact, then works the problem."},'
     || '{"score":4,"label":"Communicates","descriptor":"Keeps stakeholders informed at the right cadence while working."},'
     || '{"score":5,"label":"Leads the response","descriptor":"Stabilises first, coordinates roles, communicates deliberately, and follows through to a blameless review."}]')
) AS v (code, competency, name, description, criteria_json)
ON CONFLICT (code) DO NOTHING;
