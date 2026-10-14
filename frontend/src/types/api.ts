/**
 * Shared API types.
 *
 * These mirror the backend DTOs documented in `docs/api-documentation.md`.
 * They are hand-written rather than generated: a generator would be one more
 * step between cloning the repository and a working build. The cost is that a
 * backend change has to be reflected here, which is why anything safety
 * relevant (roles, statuses) is a union of literals rather than `string` - a
 * stale value then fails to compile instead of failing at runtime.
 */

export type RoleCode =
  | 'ROLE_CANDIDATE'
  | 'ROLE_RECRUITER'
  | 'ROLE_ADMIN'
  | 'ROLE_ORG_MANAGER';

export type UserStatus =
  | 'ACTIVE'
  | 'SUSPENDED'
  | 'PENDING_VERIFICATION'
  | 'LOCKED';

export interface AuthUser {
  id: string;
  email: string;
  fullName: string;
  status: UserStatus;
  emailVerified: boolean;
  roles: RoleCode[];
  organizationId?: string | null;
  organizationName?: string | null;
  lastLoginAt?: string | null;
  createdAt: string;
}

export interface TokenPair {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

/** The single error shape every endpoint uses. */
export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  traceId?: string;
  fieldErrors?: { field: string; message: string }[];
}

/** The backend's `PageResponse<T>`. Note `page`, not Spring's `number`. */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD' | 'EXPERT';

export type ProficiencyLevel = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED' | 'EXPERT';

export type SkillImportance = 'CRITICAL' | 'IMPORTANT' | 'NICE_TO_HAVE';

export type SessionStatus =
  | 'CREATED'
  | 'IN_PROGRESS'
  | 'SUBMITTED'
  | 'SCORED'
  | 'EXPIRED'
  | 'ABANDONED';

export type SectionType = 'OBJECTIVE' | 'CODING' | 'BEHAVIORAL';

/* ---------------------------------------------------------------------------
   Catalog
   ------------------------------------------------------------------------ */

export interface JobFamily {
  id: string;
  code: string;
  name: string;
  description?: string | null;
  displayOrder: number;
  active: boolean;
  createdAt?: string;
}

export interface JobRole {
  id: string;
  jobFamilyId: string;
  jobFamilyCode: string;
  jobFamilyName: string;
  code: string;
  title: string;
  description?: string | null;
  displayOrder: number;
  active: boolean;
}

export interface SkillCategory {
  id: string;
  code: string;
  name: string;
  description?: string | null;
  displayOrder: number;
  active: boolean;
}

export interface Skill {
  id: string;
  categoryId: string;
  categoryCode: string;
  categoryName: string;
  code: string;
  name: string;
  description?: string | null;
  targetQuestionCount: number;
  displayOrder: number;
  active: boolean;
  aliases: string[];
}

export interface Technology {
  id: string;
  skillId: string;
  skillCode: string;
  skillName: string;
  code: string;
  name: string;
  vendor?: string | null;
  description?: string | null;
  active: boolean;
}

export interface ExperienceBand {
  id: string;
  code: string;
  name: string;
  seniorityLabel: string;
  description?: string | null;
  minMonths: number;
  maxMonths?: number | null;
  displayOrder: number;
  active: boolean;
}

export interface RoleSkillRequirement {
  id: string;
  jobRoleId: string;
  skillId: string;
  skillCode: string;
  skillName: string;
  importance: SkillImportance;
  minProficiency: ProficiencyLevel;
  minExperienceMonths: number;
  maxExperienceMonths?: number | null;
}

/* ---------------------------------------------------------------------------
   Candidate profile
   ------------------------------------------------------------------------ */

export interface CandidateSkill {
  skillId: string;
  skillCode: string;
  skillName: string;
  categoryName: string;
  proficiency: ProficiencyLevel;
  yearsExperience?: string | number | null;
  selfRating?: number | null;
  focus: boolean;
}

export interface CandidateProfile {
  id: string;
  userId: string;
  email: string;
  fullName: string;
  headline?: string | null;
  bio?: string | null;
  targetJobRoleId?: string | null;
  targetJobRoleTitle?: string | null;
  experienceYears: number;
  experienceMonths: number;
  totalExperienceMonths: number;
  targetSeniority?: string | null;
  preferredLanguage?: string | null;
  targetCompany?: string | null;
  industry?: string | null;
  location?: string | null;
  phone?: string | null;
  linkedinUrl?: string | null;
  githubUrl?: string | null;
  onboardingCompleted: boolean;
  skills: CandidateSkill[];
}

export interface CandidateSkillInput {
  skillId: string;
  proficiency: ProficiencyLevel;
  yearsExperience?: number | null;
  selfRating?: number | null;
  focus?: boolean | null;
}

export interface CandidateProfileInput {
  headline?: string;
  bio?: string;
  targetJobRoleId?: string | null;
  experienceYears: number;
  experienceMonths: number;
  targetSeniority?: string;
  preferredLanguage?: string;
  targetCompany?: string;
  industry?: string;
  location?: string;
  phone?: string;
  linkedinUrl?: string;
  githubUrl?: string;
  onboardingCompleted: boolean;
  skills: CandidateSkillInput[];
}

export interface SkillGap {
  skillId: string;
  skillCode: string;
  skillName: string;
  met: boolean;
}

export interface CandidateProgress {
  profileCompletionPercent: number;
  onboardingCompleted: boolean;
  targetRoleSelected: boolean;
  declaredSkillCount: number;
  focusSkillCount: number;
  requiredSkillCount: number;
  requirementsMet: number;
  readinessPercent: number;
  gaps: SkillGap[];
}


/* ---------------------------------------------------------------------------
   Assessment sessions
   ------------------------------------------------------------------------ */

export type SessionMode = 'FULL_INTERVIEW' | 'PRACTICE';

export type DifficultyPreference = 'EASY' | 'BALANCED' | 'HARD' | 'ADAPTIVE';

export type SectionStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED';

export type AssessmentQuestionStatus =
  | 'PENDING'
  | 'ANSWERED'
  | 'SKIPPED'
  | 'FLAGGED';

export type QuestionType =
  | 'MCQ_SINGLE'
  | 'MCQ_MULTI'
  | 'TRUE_FALSE'
  | 'SHORT_ANSWER'
  | 'LONG_FORM'
  | 'CODE_OUTPUT_PREDICTION'
  | 'SQL_OUTPUT_PREDICTION'
  | 'CODING_CHALLENGE'
  | 'DEBUGGING'
  | 'CODE_REVIEW'
  | 'TEST_CASE_DESIGN'
  | 'SQL_QUERY'
  | 'API_DESIGN'
  | 'SYSTEM_DESIGN'
  | 'ARCHITECTURE_TRADEOFF'
  | 'INCIDENT_SIMULATION'
  | 'ROOT_CAUSE_ANALYSIS'
  | 'RESUME_BASED'
  | 'JD_BASED'
  | 'BEHAVIORAL'
  | 'SITUATIONAL'
  | 'LEADERSHIP_SCENARIO';

/** The question types whose answer is free text rather than a choice. */
export const FREE_TEXT_QUESTION_TYPES: QuestionType[] = [
  'SHORT_ANSWER',
  'LONG_FORM',
  'CODE_OUTPUT_PREDICTION',
  'SQL_OUTPUT_PREDICTION',
  'TEST_CASE_DESIGN',
  'SQL_QUERY',
  'API_DESIGN',
  'SYSTEM_DESIGN',
  'ARCHITECTURE_TRADEOFF',
  'INCIDENT_SIMULATION',
  'ROOT_CAUSE_ANALYSIS',
  'RESUME_BASED',
  'JD_BASED',
  'BEHAVIORAL',
  'SITUATIONAL',
  'LEADERSHIP_SCENARIO',
  'CODE_REVIEW',
  'DEBUGGING',
];

export interface InterviewConfigInput {
  jobRoleId: string;
  experienceYears: number;
  experienceMonths: number;
  skillIds: string[];
  durationMinutes: number;
  sectionTypes: SectionType[];
  difficultyPreference?: DifficultyPreference;
  mode?: SessionMode;
  resumeId?: string | null;
  jobDescriptionId?: string | null;
  targetCompany?: string;
  targetIndustry?: string;
  preferredLanguage?: string;
  targetSeniority?: string;
  focusTopics?: string[];
  selectionSeed?: number | null;
}

export interface SessionSection {
  id: string;
  sectionType: SectionType;
  title: string;
  displayOrder: number;
  durationMinutes: number;
  weight: string | number;
  status: SectionStatus;
  questionCount: number;
  startedAt?: string | null;
  completedAt?: string | null;
}

export interface Session {
  id: string;
  title: string;
  status: SessionStatus;
  mode: SessionMode;
  adaptive: boolean;
  difficultyPreference: DifficultyPreference;
  requestedDurationMinutes: number;
  experienceMonthsSnapshot: number;
  objectiveWeight: string | number;
  codingWeight: string | number;
  behavioralWeight: string | number;
  jobRoleId?: string | null;
  jobRoleTitle?: string | null;
  totalQuestions: number;
  startedAt?: string | null;
  expiresAt?: string | null;
  submittedAt?: string | null;
  secondsRemaining?: number | null;
  sections: SessionSection[];
  warnings: string[];
  createdAt: string;
}

export interface ServedOption {
  id: string;
  label: string;
  text: string;
  displayOrder: number;
}

export interface SavedAnswer {
  answerText?: string | null;
  booleanAnswer?: boolean | null;
  selectedOptionIds: string[];
  timeSpentSeconds: number;
}

export interface ServedQuestion {
  assessmentQuestionId: string;
  sectionId: string;
  sectionType: SectionType;
  displayOrder: number;
  publicRef: string;
  questionText: string;
  questionType: QuestionType;
  difficulty: Difficulty;
  topic?: string | null;
  subtopic?: string | null;
  skillName?: string | null;
  maxScore: string | number;
  estimatedTimeSeconds: number;
  status: AssessmentQuestionStatus;
  options: ServedOption[];
  savedAnswer?: SavedAnswer | null;
  /** Present only for coding types; the handle for `/coding/challenges/{id}`. */
  codingChallengeId?: string | null;
}

/** The question types that open the code editor rather than a text box. */
export const CODING_QUESTION_TYPES: QuestionType[] = [
  'CODING_CHALLENGE',
  'DEBUGGING',
  'SQL_QUERY',
];

export interface SaveAnswerInput {
  answerText?: string | null;
  booleanAnswer?: boolean | null;
  selectedOptionIds?: string[] | null;
  timeSpentSeconds?: number | null;
  flagged?: boolean | null;
}

export interface AnswerState {
  assessmentQuestionId: string;
  displayOrder: number;
  sectionId: string;
  status: AssessmentQuestionStatus;
  attempted: boolean;
  timeSpentSeconds: number;
}

/* ------------------------------------------------------------------ */
/* Coding challenges                                                    */
/* ------------------------------------------------------------------ */

export interface LanguageOption {
  language: string;
  displayName: string;
  fileExtension: string;
  starterCode?: string | null;
}

export interface PublicTestCase {
  id: string;
  name: string;
  stdin?: string | null;
  expectedOutput?: string | null;
}

export interface Challenge {
  id: string;
  questionId: string;
  problemStatement: string;
  constraintsText?: string | null;
  inputSpec?: string | null;
  outputSpec?: string | null;
  sampleIoJson?: string | null;
  challengeKind?: string | null;
  timeLimitMs: number;
  memoryLimitMb: number;
  languages: LanguageOption[];
  publicTestCases: PublicTestCase[];
  hiddenTestCount: number;
  /**
   * False when the sandbox is unreachable. The workspace stays usable —
   * the candidate can still write and save code — but Run and Submit are
   * disabled rather than failing at the click.
   */
  executionAvailable: boolean;
  executionUnavailableReason?: string | null;
}

export interface CodeRunInput {
  language: string;
  sourceCode: string;
  stdin?: string | null;
  assessmentQuestionId?: string | null;
}

export interface ExecutionResult {
  testCaseName: string;
  status: string;
  passed: boolean;
  stdout?: string | null;
  stderr?: string | null;
  exitCode?: number | null;
  executionTimeMs?: number | null;
  memoryKb?: number | null;
}

export interface Submission {
  id: string;
  challengeId: string;
  kind: string;
  language: string;
  status: string;
  statusDetail?: string | null;
  compileOutput?: string | null;
  totalTests: number;
  passedTests: number;
  hiddenTestCount: number;
  hiddenTestsPassed: number;
  score?: string | number | null;
  maxScore?: string | number | null;
  totalTimeMs?: number | null;
  maxMemoryKb?: number | null;
  createdAt: string;
  completedAt?: string | null;
  /** Public cases only; hidden cases are reduced to the counts above. */
  results: ExecutionResult[];
}

/* ------------------------------------------------------------------ */
/* Results                                                              */
/* ------------------------------------------------------------------ */

export type ReadinessLevel =
  | 'NOT_READY'
  | 'DEVELOPING'
  | 'APPROACHING'
  | 'READY'
  | 'STRONG';

export interface SectionScore {
  section: SectionType | string;
  selected: boolean;
  score?: string | number | null;
  maxScore?: string | number | null;
  percentage?: string | number | null;
  configuredWeight?: string | number | null;
  normalizedWeight?: string | number | null;
  weightedContribution?: string | number | null;
}

export interface SkillScore {
  skillId: string;
  skillName: string;
  score?: string | number | null;
  maxScore?: string | number | null;
  percentage?: string | number | null;
  questionsAttempted: number;
  questionsCorrect: number;
}

export interface BucketScore {
  label: string;
  score?: string | number | null;
  maxScore?: string | number | null;
  percentage?: string | number | null;
  questionsAttempted: number;
  questionsCorrect: number;
}

export interface PracticeSuggestion {
  questionId: string;
  publicRef: string;
  questionText: string;
  skill?: string | null;
  topic?: string | null;
  difficulty?: string | null;
  reason?: string | null;
}

/** One line of the "how this score was reached" breakdown. */
export interface CalculationStep {
  label: string;
  formula: string;
  result: string;
  note?: string | null;
}

export interface Result {
  resultId: string;
  sessionId: string;
  sessionTitle: string;
  sessionStatus: SessionStatus | string;
  overallScore?: string | number | null;
  overallPercentage?: string | number | null;
  readinessLevel?: ReadinessLevel | string | null;
  readinessLabel?: string | null;
  readinessGuidance?: string | null;
  objective: SectionScore;
  coding: SectionScore;
  behavioral: SectionScore;
  codingTestPassRate?: string | number | null;
  codeQualityFeedback: string[];
  totalTimeSeconds: number;
  questionsAttempted: number;
  questionsTotal: number;
  skillScores: SkillScore[];
  topicScores: BucketScore[];
  difficultyScores: BucketScore[];
  strengths: string[];
  improvementAreas: string[];
  recommendedTopics: string[];
  suggestedPractice: PracticeSuggestion[];
  calculation: CalculationStep[];
  /** True when a free-text section still needs a human reviewer. */
  requiresHumanReview: boolean;
  computedAt: string;
  disclaimer: string;
}

export interface ProgressPoint {
  sessionId: string;
  title: string;
  completedAt: string;
  overallPercentage?: string | number | null;
  objectivePercentage?: string | number | null;
  codingPercentage?: string | number | null;
  behavioralPercentage?: string | number | null;
  readinessLevel?: ReadinessLevel | string | null;
}

/* ------------------------------------------------------------------ */
/* Recruiter review and feedback                                        */
/* ------------------------------------------------------------------ */

export interface RecruiterSession {
  sessionId: string;
  candidateId: string;
  candidateName: string;
  candidateEmail: string;
  title: string;
  jobRoleTitle?: string | null;
  status: SessionStatus | string;
  submittedAt?: string | null;
  createdAt: string;
  overallPercentage?: string | number | null;
  readinessLevel?: ReadinessLevel | string | null;
  requiresHumanReview: boolean;
  scored: boolean;
}

/**
 * An answer as a reviewer sees it. `answerId` is the key rubric scoring
 * needs and is not available anywhere else in the API.
 */
export interface RecruiterAnswer {
  answerId: string;
  assessmentQuestionId: string;
  displayOrder: number;
  publicRef: string;
  questionText: string;
  questionType: QuestionType;
  section?: SectionType | string | null;
  expectedAnswer?: string | null;
  rubricJson?: string | null;
  answerText?: string | null;
  booleanAnswer?: boolean | null;
  correct?: boolean | null;
  awardedScore?: string | number | null;
  maxScore?: string | number | null;
  autoScored: boolean;
  evaluationSource?: string | null;
  evaluatorNotes?: string | null;
  requiresHumanReview: boolean;
  timeSpentSeconds: number;
  answeredAt?: string | null;
}

export interface Rubric {
  id: string;
  code: string;
  competency: string;
  name: string;
  description?: string | null;
  maxScore: string | number;
  criteriaJson?: string | null;
  active: boolean;
}

export interface RubricScore {
  id: string;
  rubricId: string;
  rubricCode: string;
  competency: string;
  rubricName: string;
  score: string | number;
  maxScore: string | number;
  evidence: string;
  rationale?: string | null;
  aiAssisted: boolean;
  reviewed: boolean;
  reviewedAt?: string | null;
}

export interface RubricScoreInput {
  rubricId: string;
  score: number;
  /** The reviewer must cite what in the answer justifies the score. */
  evidence: string;
  rationale?: string;
}

export type Recommendation =
  | 'STRONG_NO'
  | 'NO'
  | 'NEUTRAL'
  | 'YES'
  | 'STRONG_YES';

export interface InterviewFeedback {
  id: string;
  sessionId: string;
  recruiterId: string;
  recruiterName: string;
  overallRecommendation: Recommendation;
  strengths?: string | null;
  concerns?: string | null;
  notes?: string | null;
  competencyRatingsJson?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface InterviewFeedbackInput {
  overallRecommendation: Recommendation;
  strengths?: string;
  concerns?: string;
  notes?: string;
  competencyRatingsJson?: string;
}

export interface CandidateFeedback {
  id: string;
  sessionId: string;
  authorId: string;
  authorName: string;
  content: string;
  rating?: number | null;
  createdAt: string;
}

export interface CandidateFeedbackInput {
  content: string;
  rating?: number;
}
