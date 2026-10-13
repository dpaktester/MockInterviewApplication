# PROJECT: NEXT ROUND PREP

## 1. Role and Objective

Act as a Principal Software Architect, Senior Java Full-Stack Developer, QA Automation Architect, DevOps Engineer, Database Architect, UI/UX Designer, and Technical Recruiter.

Design, develop, test, and package a complete, production-oriented mock interview preparation platform named **Next Round Prep**.

**Application name:** Next Round Prep  
**Tagline:** From coding practice to career success.

Build a functional full-stack web application with a polished, responsive user interface, a secure backend, persistent PostgreSQL storage, an online coding IDE, interview assessments, scoring, and Docker-based deployment.

Do not generate only a landing page, wireframes, static JSON, pseudocode, or disconnected UI components. Generate the actual source code, database schema, migrations, test cases, configuration, documentation, and deployment files needed to run the application.

The final deliverable must be a downloadable ZIP archive containing the complete source project.

## 2. Technology Stack and Architecture

Use the following technology stack.

### Backend
- Java 21 LTS.
- Spring Boot 3.x, using a mutually compatible stable release.
- Spring MVC and REST APIs.
- Spring Security.
- Spring Data JPA and Hibernate.
- Bean Validation.
- Maven.
- JWT-based authentication with secure refresh-token handling, or an equivalently secure session-based design.
- OpenAPI/Swagger documentation.
- Structured application logging.
- Centralized exception handling.
- Role-based access control.

### Architecture
Use a layered MVC architecture with clear separation of concerns:

- Model: JPA entities, domain models, DTOs and validation.
- View: server-rendered Thymeleaf pages or a separate frontend that consumes the Spring MVC REST APIs.
- Controller: MVC controllers and REST controllers.
- Service: business logic, interview generation, evaluation and scoring.
- Repository: persistence and database queries.
- Security: authentication, authorization and access policies.
- Integration: coding execution, resume parsing, document processing and optional AI services.

Prefer a maintainable modular monolith rather than unnecessary microservices.

### Frontend
- React with TypeScript.
- Vite.
- Responsive design for desktop, tablet and mobile.
- Accessible forms, navigation, dialogs, tables and charts.
- Monaco Editor or an equivalent professional code editor.
- A modern component library or consistent custom design system.
- API integration with the Java backend.

If choosing React as the View layer, document how the React frontend and Spring MVC backend work together.

### Database
- PostgreSQL as the primary database.
- Flyway database migrations.
- Proper foreign keys, indexes, constraints and transaction management.
- Pagination and filtering for large question banks.
- Seed data for initial development and demonstration.
- No hardcoded production credentials.

### Infrastructure
- Docker and Docker Compose.
- Multi-stage Dockerfiles for the frontend and backend.
- PostgreSQL container with a persistent volume.
- Environment-based configuration.
- Health checks and readiness checks.
- `.env.example`.
- `.dockerignore`.
- `.gitignore`.
- Optional reverse proxy configuration.
- Clear instructions for local development and containerized execution.

Use compatible, stable dependency versions and pin container image versions where practical.

## 3. User Personas and Roles

Support the following personas.

### A. Candidate
The primary user who wants to prepare for interviews, improve technical skills, practice coding, assess behavioral readiness and track career progress.

Candidate capabilities:
- Register and sign in.
- Create and update a profile.
- Enter experience and target job role.
- Select technologies and skill levels.
- Upload an optional resume.
- Provide an optional job description.
- Start a personalized mock interview.
- Take objective, coding and behavioral assessments.
- Use an online IDE.
- Save progress and review previous attempts.
- View scores, strengths, weaknesses and recommendations.
- Practice questions by topic or take a complete mock interview.

### B. Recruiter or Interviewer
Capabilities:
- Create job descriptions and interview templates.
- Select required skills, proficiency levels and experience ranges.
- Configure assessments and question selection rules.
- Review authorized candidate assessment results.
- View coding submissions, test results and evaluation evidence.
- Add structured interview feedback.
- Compare candidates using consistent, job-related criteria.

Candidate data and results must only be accessible to authorized users.

### C. Administrator
Capabilities:
- Manage users, roles and permissions.
- Manage skills, technologies, roles and experience bands.
- Create, edit, approve, import, archive and version questions.
- Manage question categories and difficulty levels.
- Configure assessment blueprints and scoring rubrics.
- Review failed imports and question quality.
- View platform usage, assessment statistics and audit events.
- Manage application settings and supported IDE languages.

### D. Optional Organization Manager
Allow organization-level management of teams, job openings, interview templates and reporting. Enforce organization-level data isolation.

Do not expose confidential answer keys or hidden test cases to candidates.

## 4. Supported Hiring Roles

Build a configurable role taxonomy that covers the following job families.

### Software Development
- Backend Developer.
- Frontend Developer.
- Full-Stack Developer.
- Software Engineer.
- API Developer.
- Mobile Developer.
- Application Developer.
- Microservices Developer.

### Quality Engineering and Automation
- Manual QA Engineer.
- QA Engineer.
- Automation Test Engineer.
- SDET.
- Performance Test Engineer.
- API Test Engineer.
- Mobile Test Engineer.
- Test Architect.
- QA Lead.

### Database and Data
- Database Developer.
- Database Administrator (DBA).
- SQL Developer.
- Data Engineer.
- ETL Testing Engineer.
- Data Quality Engineer.

### Business and Analysis
- Business Analyst (BA).
- Technical Business Analyst.
- Systems Analyst.
- Product or Requirements Analyst.

### Infrastructure and Delivery
- DevOps Engineer.
- Site Reliability Engineer.
- Cloud Engineer.
- Platform Engineer.
- Build and Release Engineer.
- CI/CD Engineer.
- Infrastructure Automation Engineer.

### Support and Communications
- Technical Support Engineer.
- Application Support Engineer.
- Production Support Engineer.
- L1, L2 and L3 Support Engineer.
- Network Support Engineer.
- Telecom Engineer.
- Telecommunications Test Engineer.
- Technical Operations Engineer.

### Leadership
- Technical Lead.
- QA Lead.
- Engineering Manager.
- Principal Engineer.
- Principal Consultant.
- Delivery Manager.
- Delivery Head.
- General Manager.
- Director.
- Vice President (VP).

Make job titles, job families and their required skills configurable in the database.

## 5. Experience Bands and Seniority

Allow candidates to enter their exact experience in years and months. Do not force them into a predefined experience band.

Provide these default hiring bands:

- 1 to 3 years: Fresher / Junior / Early Career.
- More than 3 to 6 years: Associate Consultant.
- More than 6 to 10 years: Consultant.
- More than 10 to 15 years: Principal Consultant.
- More than 15 years: Director, VP, Delivery Head, General Manager or another appropriate senior role.

Treat these bands as configurable business rules. Resolve overlaps consistently and document the boundaries.

Do not assume a seniority title solely from years of experience. Consider the target position, actual responsibilities, technical depth and leadership expectations.

Allow administrators to add graduate/fresher tracks below one year without changing the existing default hiring bands.

## 6. Technology and Skills Catalog

Create a searchable, extensible technology catalog organized by job family, skill category and proficiency level.

Include, at minimum, the following.

### Programming Languages
- Java.
- C# and .NET.
- Python.
- JavaScript.
- TypeScript.
- C and C++.
- Go.
- PHP.
- Ruby.
- Kotlin.
- Swift.
- Bash and PowerShell.

### Frontend Development
- HTML5.
- CSS3.
- JavaScript and TypeScript.
- React.
- Angular.
- Vue.
- Next.js.
- Browser fundamentals.
- Responsive design.
- Accessibility.
- Frontend testing.
- Web performance.
- State management.

### Backend Development
- Java and Spring Boot.
- Spring MVC, Spring Security and Spring Data JPA.
- C# and ASP.NET Core.
- Python and Django/FastAPI/Flask.
- Node.js and Express/NestJS.
- REST APIs.
- GraphQL.
- Authentication and authorization.
- Microservices.
- Distributed systems.
- Messaging and event-driven architecture.
- Caching.
- API security.
- Performance and scalability.

### QA, Automation and SDET
- Testing fundamentals.
- SDLC and STLC.
- Test design techniques.
- Boundary value analysis.
- Equivalence partitioning.
- Decision tables.
- State transition testing.
- Exploratory testing.
- Regression testing.
- Smoke and sanity testing.
- Java with Selenium.
- Selenium WebDriver.
- Playwright with TypeScript/JavaScript.
- Cypress.
- Appium.
- REST Assured.
- Postman.
- API automation.
- Contract testing.
- TestNG.
- JUnit.
- pytest.
- Cucumber and BDD.
- Page Object Model.
- Data-driven testing.
- Framework architecture.
- Flaky-test diagnosis.
- Parallel execution.
- Test reporting.
- Allure.
- Performance testing with JMeter or k6.
- Security testing fundamentals.
- Accessibility testing.
- Mobile and cross-browser testing.
- CI-integrated automated testing.

### Databases
- SQL.
- PostgreSQL.
- MySQL.
- SQL Server.
- Oracle Database.
- MongoDB.
- Redis.
- Elasticsearch.
- DynamoDB.
- Cassandra.
- Database design.
- Normalization.
- Indexing.
- Joins.
- Transactions.
- Isolation levels.
- Query optimization.
- Execution plans.
- Stored procedures.
- Functions and triggers.
- Backup and recovery.
- Replication.
- High availability.
- Database security.
- NoSQL data modeling.

### DevOps, Cloud and Delivery
- Git.
- GitHub.
- GitLab.
- Bitbucket.
- GitHub Actions.
- Jenkins.
- GitLab CI/CD.
- Azure DevOps.
- Maven.
- Gradle.
- Docker.
- Docker Compose.
- Kubernetes.
- Helm.
- Terraform.
- Ansible.
- Linux.
- Networking.
- Nginx.
- AWS.
- Microsoft Azure.
- Google Cloud.
- CI/CD pipelines.
- Infrastructure as Code.
- Secrets management.
- Monitoring and observability.
- Prometheus.
- Grafana.
- OpenTelemetry.
- Log aggregation.
- Incident response.
- Deployment strategies.
- Rollback and disaster recovery.

### Business Analysis
- Requirements gathering.
- Stakeholder management.
- BRD, FRD and SRS.
- User stories.
- Acceptance criteria.
- Use cases.
- BPMN.
- UML.
- Process mapping.
- Gap analysis.
- Agile and Scrum.
- Backlog refinement.
- Jira and Confluence.
- UAT.
- Traceability matrices.
- Risk and impact analysis.
- SQL and reporting fundamentals.

### DBA and Data Engineering
- Database administration.
- Performance tuning.
- Monitoring.
- Backup and restore.
- Replication.
- Disaster recovery.
- Database migrations.
- Security and permissions.
- ETL/ELT.
- Data pipelines.
- Data warehousing.
- Data modeling.
- Data quality.
- Scheduling and orchestration.

### Telecom and Network Engineering
- TCP/IP.
- DNS.
- DHCP.
- Routing and switching.
- VLANs.
- Firewalls.
- VPNs.
- OSI model.
- SIP.
- VoIP.
- IMS fundamentals.
- LTE and 5G fundamentals.
- Telecom protocols.
- Packet capture and analysis.
- Network troubleshooting.
- Service availability.
- Incident diagnosis.

### Technical Support
- Troubleshooting methodology.
- Windows and Linux fundamentals.
- Networking fundamentals.
- Operating system diagnostics.
- Logs and error analysis.
- Ticket management.
- Incident, problem and change management.
- SLA and escalation.
- ITIL fundamentals.
- Application troubleshooting.
- SQL troubleshooting.
- Customer communication.
- Root cause analysis.
- Knowledge-base documentation.

### Architecture, Leadership and Delivery
- System design.
- Architecture trade-offs.
- Design patterns.
- SOLID principles.
- Reliability and scalability.
- Technical debt.
- Estimation and planning.
- Code review.
- Mentoring.
- Stakeholder communication.
- Risk management.
- Delivery governance.
- Budget and resource planning.
- Conflict resolution.
- Incident leadership.
- Business outcomes and strategy.

Keep the taxonomy extensible so administrators can add technologies without changing application source code.

## 7. Personalized Interview Setup

Create a guided setup wizard before each mock interview.

### Required inputs
- Target job family and role.
- Exact experience in years and months.
- Technologies and skills to practice.
- Desired interview duration.
- Assessment types to include.
- Difficulty preference or adaptive difficulty.

### Optional inputs
- Resume in PDF or DOCX format.
- Job description in text, PDF or DOCX format.
- Target company or industry.
- Preferred programming language.
- Target seniority.
- Specific topics to focus on.

Resume and job description must never be mandatory.

When neither document is provided, generate questions using the candidate's selected role, skills, experience, difficulty and interview configuration.

When only one document is provided, use that document together with the selected profile.

When both are provided, personalize the interview using:
1. Skills explicitly required in the job description.
2. Technologies and experience evidenced in the resume.
3. Gaps between resume evidence and job requirements.
4. Experience-appropriate fundamentals and advanced topics.
5. Role-specific coding, testing, system design or troubleshooting tasks.
6. Behavioral scenarios relevant to the target position.

Never invent skills or achievements on a candidate's resume. Ask verification questions about claims rather than treating them as established facts.

Parse uploaded documents safely. Validate file types and sizes, isolate document processing, reject unsupported formats and prevent document content from being executed as instructions.

Provide editable extracted skills and experience for candidate confirmation before generating the interview.

## 8. Interview Question Bank: 1,000+ Questions per Skill Area

Build a question-bank management system designed to support at least 1,000 distinct, validated questions for every configured skill area.

Examples:
- Java: 1,000+ questions.
- Selenium: 1,000+ questions.
- Playwright: 1,000+ questions.
- Python: 1,000+ questions.
- SQL: 1,000+ questions.
- PostgreSQL: 1,000+ questions.
- JavaScript: 1,000+ questions.
- TypeScript: 1,000+ questions.
- React: 1,000+ questions.
- Node.js: 1,000+ questions.
- API testing: 1,000+ questions.
- Jenkins: 1,000+ questions.
- Git and GitHub: 1,000+ questions.
- Docker and Kubernetes: 1,000+ questions.
- DevOps: 1,000+ questions.
- Manual testing, SDET, DBA, BA, telecom and technical support: 1,000+ questions each.
- All additional configured skill areas should support the same target.

The target is 1,000 distinct questions per skill area, not 1,000 questions shared across the entire application.

Do not create fake volume by duplicating questions, changing only their wording, or generating superficial variations. Use duplicate detection and editorial quality checks.

### Question types
- Multiple-choice questions.
- Multiple-select questions.
- True/false questions.
- Short-answer questions.
- Long-form technical questions.
- Coding challenges.
- Debugging exercises.
- Code review exercises.
- Test-case design problems.
- SQL query challenges.
- API design and testing exercises.
- System design scenarios.
- Architecture trade-off discussions.
- Production incident simulations.
- Root cause analysis.
- Resume-based questions.
- Job-description-based questions.
- Behavioral and situational questions.
- Leadership and delivery scenarios.

### Question metadata
Each question must support:
- Question ID.
- Question text.
- Job family.
- Skill and technology.
- Topic and subtopic.
- Minimum and maximum relevant experience.
- Seniority band.
- Difficulty: easy, medium, hard, expert.
- Question type.
- Expected answer or evaluation rubric.
- Explanation.
- Score and weighting.
- Estimated answer time.
- Required prerequisites.
- Tags.
- Source or author.
- Review and approval status.
- Version.
- Active or archived status.
- Created and updated timestamps.

Coding questions must additionally support:
- Problem statement.
- Constraints.
- Input and output specifications.
- Starter code.
- Sample inputs and outputs.
- Language support.
- Public test cases.
- Hidden test cases.
- Time and memory limits.
- Expected solution approach.
- Complexity expectations.
- Reference solutions.
- Evaluation rules.

Hidden test cases and reference answers must never be sent to the candidate's browser.

### Question generation and ingestion
Implement:
- CSV and JSON question imports.
- An admin question editor.
- Bulk validation and error reporting.
- Duplicate detection.
- Question approval workflows.
- Optional AI-assisted question generation through a configurable provider.
- Review status for AI-generated content.
- Seed questions for every major job family.
- A documented batch-import pipeline for building the 1,000+ question bank.

Use deterministic templates only as scaffolding, not as a replacement for genuine question diversity.

Track actual approved question counts by skill and experience band. Show administrators which skill areas have reached the target and which remain incomplete.

Do not claim the initial ZIP contains tens of thousands of validated questions unless those questions are genuinely included.

## 9. Three Assessment Types

The platform must support all three assessment types independently and in combined interview sessions.

### Assessment A: Objective Test

Include:
- Single-answer MCQs.
- Multiple-answer MCQs.
- True/false questions.
- Code-output prediction.
- SQL-output prediction.
- Technical scenario questions.
- Tool and command knowledge.
- Troubleshooting decisions.

Features:
- Configurable time limit.
- Randomized question selection.
- Configurable topic and difficulty weighting.
- Optional negative marking.
- Automatic scoring for objectively gradable questions.
- Autosave and resume.
- Question navigation.
- Review and submit.
- Server-side answer validation.
- Final score and topic-wise performance.

Do not reveal answer keys before submission.

### Assessment B: Subjective and Problem-Solving Test Using an IDE

Support coding and technical exercises based on the candidate's role.

Examples:
- Java or C# programming challenges.
- Python algorithm exercises.
- JavaScript and TypeScript problems.
- Backend API implementation.
- Frontend component development.
- SQL query writing.
- MongoDB query and data-modeling exercises.
- Selenium and Playwright automation.
- API test automation.
- Test framework design.
- Debugging broken code.
- Code review.
- CI/CD pipeline troubleshooting.
- Docker and Kubernetes configuration exercises.
- Log analysis.
- System design.
- Technical written responses.
- Test strategy and test-case creation.

#### Online IDE
Build a dedicated coding workspace with:
- Language selector dropdown.
- Technology/framework selector where applicable.
- Monaco Editor or equivalent.
- Syntax highlighting.
- Line numbers.
- Starter code.
- Run button.
- Submit button.
- Reset code option.
- Standard input support.
- Standard output and error panels.
- Compile and runtime error display.
- Test-case results.
- Execution status.
- Execution time and resource limits.
- Code autosave.
- Submission history.
- Keyboard shortcuts.
- Responsive layout.
- Clear empty, loading, success and failure states.

Allow the candidate to choose from the supported languages in a dropdown. Dynamically display only languages and runtimes available for the selected challenge.

Support Java, C#, Python, JavaScript, TypeScript, SQL and other languages where the execution environment is configured.

For browser-based frontend exercises, provide a separate preview environment or an explicitly documented alternative.

#### Secure code execution
Do not execute arbitrary candidate code inside the Spring Boot application process, the frontend server or the PostgreSQL container.

Use an isolated execution service or sandbox, such as a properly configured self-hosted runner or a supported remote execution provider.

Require:
- Container or equivalent sandbox isolation.
- Non-root execution.
- No privileged containers.
- CPU, memory, process and execution-time limits.
- Network access disabled by default.
- Restricted filesystem access.
- Per-execution cleanup.
- Runtime and image allowlists.
- Rate limits and concurrency controls.
- Separation between public and hidden test cases.
- Protection against command injection and sandbox escape.
- No access to application secrets or database credentials.

Document all sandbox limitations and security requirements.

For SQL challenges, execute queries against isolated, disposable test databases with restricted permissions and statement timeouts.

#### Coding evaluation
Evaluate using:
- Compilation or execution success.
- Hidden and public test cases.
- Functional correctness.
- Edge cases.
- Time and memory limits.
- Code quality.
- Maintainability.
- Readability.
- Algorithmic efficiency when relevant.
- Appropriate testing practices.
- Problem-specific scoring rubrics.

Use deterministic automated evaluation wherever possible. Use AI-assisted code review only as an optional additional signal, not as a substitute for test execution.

Support partial credit and explain failures after submission or when permitted by the interview configuration.

### Assessment C: Behavioral and Company-Fit Assessment

Evaluate job-related competencies such as:
- Communication.
- Teamwork.
- Ownership.
- Accountability.
- Problem-solving approach.
- Adaptability.
- Learning mindset.
- Conflict resolution.
- Stakeholder management.
- Customer orientation.
- Time management.
- Leadership.
- Mentoring.
- Ethical decision-making.
- Incident handling.
- Delivery ownership.
- Decision-making under uncertainty.

Use structured situational questions, STAR-style prompts and role-specific scenarios.

Allow candidates to submit written responses and optionally record audio or video only when recording has been explicitly enabled with appropriate consent and privacy controls.

Provide a configurable company-values questionnaire based on explicitly defined job-related values.

Do not infer personality, honesty, mental health, protected traits or future job performance from facial expressions, voice characteristics, emotion recognition or other biometric proxies.

Do not make unsupported claims that the platform can objectively determine whether a candidate is a company fit.

Score answers using transparent, job-related rubrics, with behavioral feedback and supporting evidence. Treat automated evaluation as advisory and allow human review.

Avoid discriminatory questions and do not score candidates on protected characteristics or irrelevant personal information.

## 10. Adaptive Interview Engine

Create a service that selects and sequences questions based on:
- Selected role.
- Exact experience.
- Skill proficiency.
- Resume evidence, if supplied.
- Job description requirements, if supplied.
- Requested assessment types.
- Interview duration.
- Previous answers and assessment performance, when adaptive mode is enabled.

Use a configurable selection strategy, for example:
- Fundamentals and core concepts.
- Practical application.
- Debugging and problem-solving.
- Advanced concepts.
- Architecture and design.
- Leadership and delivery, where relevant.

Increase or decrease difficulty based on observed performance only when adaptive mode is enabled.

Avoid selecting duplicate questions within the same interview. Track previously attempted questions and allow administrators to configure question reuse.

Use weighted random selection, skill coverage targets, prerequisite rules and difficulty constraints.

If resume or JD parsing fails, gracefully fall back to the user's selected skills and experience.

Never generate an interview with zero valid questions without showing a useful error and recovery option.

## 11. Scoring and Reporting

Provide configurable assessment weights.

Example default:
- Objective assessment: 30%.
- Coding and problem-solving assessment: 50%.
- Behavioral assessment: 20%.

Allow administrators to change the weights. Normalize the weights and clearly handle assessments that are not selected.

Display:
- Overall score.
- Objective score.
- Coding score.
- Behavioral rubric score.
- Skill-wise scores.
- Topic-wise accuracy.
- Coding test pass rate.
- Code quality feedback.
- Time spent.
- Difficulty-wise performance.
- Strengths.
- Areas for improvement.
- Recommended topics.
- Suggested practice questions.
- Interview readiness indicators.
- Historical progress.

Show how each score was calculated.

Do not present a practice score as a guaranteed hiring probability or as a validated prediction of employment success.

Provide downloadable assessment reports in PDF or CSV where appropriate.

## 12. User Interface and Pages

Build a professional, modern interface with consistent navigation and a clear design system.

Required pages:

1. Landing page.
2. Registration and login.
3. Password recovery.
4. Candidate onboarding.
5. Candidate dashboard.
6. Profile and skill management.
7. Resume upload and parsing review.
8. Job description upload and review.
9. Interview configuration wizard.
10. Technology and skill browser.
11. Question practice page.
12. Objective test interface.
13. Coding IDE workspace.
14. Behavioral assessment interface.
15. Interview session overview.
16. Results and feedback dashboard.
17. Historical attempts and progress.
18. Recruiter dashboard.
19. Job description management.
20. Interview template management.
21. Candidate results and review.
22. Administrator dashboard.
23. Question bank management.
24. Bulk import and validation.
25. Skill and technology taxonomy management.
26. User and role management.
27. Audit log viewer.
28. Application settings.
29. Access denied and not-found pages.
30. Error and maintenance pages.

### Visual direction
Use a clean, professional, technology-focused design.

Suggested design:
- Deep navy or charcoal base.
- Indigo or blue primary actions.
- Subtle accent colors.
- Readable typography.
- Cards with restrained shadows.
- Clear progress indicators.
- Accessible color contrast.
- Light and dark themes if practical.
- Responsive navigation.
- Helpful empty states.
- Consistent loading skeletons.
- Accessible keyboard navigation.

Landing page headline:
"Prepare Smarter. Perform Better. Get to Your Next Round."

Subheadline:
"Practice role-specific interviews, solve real coding problems, and build the skills that move your career forward."

Primary CTA: "Start Mock Interview".

Secondary CTA: "Explore Skills".

Show the three assessment types, supported role families, personalized practice workflow and progress tracking.

Avoid fake testimonials, fabricated customer logos, unsupported success rates and claims of guaranteed employment.

## 13. Database Design

Create normalized, maintainable PostgreSQL tables, including suitable equivalents of:

- users
- roles
- user_roles
- candidate_profiles
- organizations
- organization_members
- job_descriptions
- resumes
- parsed_resume_skills
- skill_categories
- skills
- technologies
- job_families
- job_roles
- role_skill_requirements
- experience_bands
- questions
- question_versions
- question_options
- question_tags
- question_skills
- question_import_batches
- question_review_records
- coding_challenges
- coding_test_cases
- reference_solutions
- assessment_templates
- assessment_sections
- assessment_sessions
- assessment_questions
- candidate_answers
- code_submissions
- code_execution_results
- behavioral_rubrics
- behavioral_rubric_scores
- assessment_results
- skill_scores
- candidate_feedback
- interview_feedback
- audit_events
- refresh_tokens or session records
- application_settings

Adjust the schema where appropriate and explain important design decisions.

Use UUIDs or another consistent identifier strategy.

Store timestamps consistently. Use appropriate constraints and indexes. Keep hidden test cases, reference answers, credentials and confidential recruiter notes inaccessible to unauthorized users.

Use Flyway for versioned schema creation and updates.

## 14. API Design

Implement REST endpoints with validation, authentication and authorization.

Example API groups:

Authentication:
- POST /api/v1/auth/register
- POST /api/v1/auth/login
- POST /api/v1/auth/refresh
- POST /api/v1/auth/logout

Candidate:
- GET /api/v1/candidates/me
- PUT /api/v1/candidates/me
- GET /api/v1/candidates/me/progress

Skills:
- GET /api/v1/skills
- GET /api/v1/technologies
- GET /api/v1/job-roles

Documents:
- POST /api/v1/resumes
- POST /api/v1/job-descriptions
- GET /api/v1/documents/{id}/status

Questions:
- GET /api/v1/questions
- GET /api/v1/questions/{id}
- POST /api/v1/admin/questions
- PUT /api/v1/admin/questions/{id}
- POST /api/v1/admin/questions/import
- GET /api/v1/admin/questions/counts

Interviews:
- POST /api/v1/interviews
- GET /api/v1/interviews/{id}
- POST /api/v1/interviews/{id}/start
- GET /api/v1/interviews/{id}/questions
- POST /api/v1/interviews/{id}/answers
- POST /api/v1/interviews/{id}/submit

Coding:
- POST /api/v1/code/run
- POST /api/v1/code/submit
- GET /api/v1/code/submissions/{id}

Results:
- GET /api/v1/results/{id}
- GET /api/v1/results/{id}/report

Recruiter and admin endpoints must enforce permissions and organizational boundaries.

Use consistent response DTOs, HTTP status codes, pagination, filtering and error formats.

Do not expose JPA entities directly as public API responses.

Document all endpoints in OpenAPI/Swagger.

## 15. AI Integration

Make AI integration optional and provider-agnostic.

Support configuration for a compatible LLM API to assist with:
- Resume skill extraction.
- Job description analysis.
- Personalized question suggestions.
- Subjective answer feedback.
- Code review assistance.
- Behavioral rubric feedback.
- Study-plan recommendations.

Requirements:
- API keys must be provided through environment variables or a secret manager.
- No API key may be committed to the ZIP.
- Provide a deterministic fallback mode when AI is not configured.
- Validate AI output against structured schemas.
- Treat uploaded documents and candidate answers as untrusted content.
- Prevent prompt injection from uploaded resumes, job descriptions and answers.
- Never let AI-generated text execute SQL, commands or code without the corresponding validated execution workflow.
- Store appropriate evaluation evidence and rubric outputs.
- Disclose when feedback is AI-assisted.
- Allow human review for high-impact evaluations.

Do not require a paid AI API just to start the application or explore seeded features.

## 16. Security and Privacy

Implement:
- Password hashing using an appropriate adaptive password hash.
- Secure authentication and authorization.
- Input validation and output encoding.
- Protection against SQL injection, XSS, CSRF where applicable, SSRF and unsafe file uploads.
- Request rate limiting.
- Safe error messages.
- Security headers.
- Restricted CORS configuration.
- Secrets management.
- File-size and content-type limits.
- Audit logging for sensitive administrative actions.
- Secure session/token lifecycle.
- Data access controls.
- Configurable retention and deletion policies.
- Safe handling of candidate personal information.

Never log passwords, authentication tokens, API keys, hidden test cases or unnecessary personal data.

## 17. Testing Requirements

Create actual automated tests.

### Backend
- JUnit 5.
- Spring Boot testing.
- Mockito where appropriate.
- Integration tests using Testcontainers or an equivalent PostgreSQL test environment.
- Repository tests.
- Service tests.
- Controller and API tests.
- Authentication and authorization tests.
- Validation and exception tests.
- Interview selection and scoring tests.

### Frontend
- Vitest.
- React Testing Library.
- Form validation tests.
- Component tests.
- API error-state tests.
- Interview flow tests.

### End-to-end
- Playwright tests for:
  - Registration and login.
  - Candidate onboarding.
  - Interview configuration.
  - Objective assessment.
  - Coding IDE interactions.
  - Submission and result display.
  - Admin question management.
  - Unauthorized-access prevention.

Include test commands and distinguish fast unit tests from integration and end-to-end tests.

## 18. Docker and Local Development

Provide:
- Backend Dockerfile.
- Frontend Dockerfile.
- Docker Compose configuration.
- PostgreSQL service.
- Optional isolated code execution service.
- Optional reverse proxy.
- Health checks.
- Persistent database volume.
- Database initialization and migration flow.
- Environment configuration examples.
- Development and production-oriented profiles.

The default deployment must not expose PostgreSQL publicly unless explicitly configured.

Do not place the application and untrusted code execution in the same security boundary.

Ensure all services have appropriate health checks and dependency readiness handling.

## 19. Seed Data and Demo Experience

Include useful seed data for immediate testing.

At minimum:
- Admin, recruiter and candidate demo accounts.
- Clearly documented development-only credentials.
- A range of job families.
- Core technologies.
- Experience bands.
- Approved questions across major categories.
- MCQ examples with explanations.
- Coding challenges with starter code and test cases.
- Behavioral questions with evaluation rubrics.
- Example assessment templates.

Include representative questions across Java, Python, JavaScript, TypeScript, C#, SQL, PostgreSQL, Selenium, Playwright, API testing, Jenkins, GitHub, Docker, Kubernetes, DevOps, BA, DBA, telecom and technical support.

Make clear which categories have sample data and which have reached the 1,000-question target.

Do not advertise sample seed data as a complete 1,000-question bank.

## 20. ZIP Deliverable and Project Structure

Create a complete project with a structure similar to:

next-round-prep/
  README.md
  LICENSE
  .gitignore
  .dockerignore
  .env.example
  docker-compose.yml
  docker-compose.dev.yml
  docker-compose.prod.yml
  docs/
    architecture.md
    database-design.md
    api-documentation.md
    question-bank-guide.md
    code-execution-security.md
    deployment-guide.md
    troubleshooting.md
  backend/
    pom.xml
    Dockerfile
    src/
      main/
        java/
        resources/
      test/
  frontend/
    package.json
    Dockerfile
    src/
      components/
      pages/
      layouts/
      hooks/
      services/
      types/
      utils/
      tests/
  database/
    migrations/
    seed/
  code-runner/
    README.md
    configuration/
  scripts/
    setup.sh
    setup.ps1
    import-questions.sh
    import-questions.ps1
    package-project.sh
    package-project.ps1
  question-bank/
    README.md
    schema/
    samples/
    import-templates/
  e2e/
    playwright.config.ts
    tests/

You may adjust this structure if a better maintainable design is justified.

Include every required source file, configuration file, migration, seed file and instruction.

Do not include `node_modules`, build output, compiled artifacts, local credentials, `.env` secrets or unnecessary temporary files.

## 21. Build and Packaging Instructions

Implement a packaging script that creates:

`next-round-prep.zip`

The ZIP must contain the complete runnable source project.

Before declaring the project complete:

1. Validate the project structure.
2. Compile the Java backend.
3. Install frontend dependencies and build the frontend.
4. Run applicable backend and frontend tests.
5. Validate Flyway migrations.
6. Validate Docker Compose configuration.
7. Test the documented startup procedure when Docker is available.
8. Confirm the frontend can reach the backend.
9. Confirm PostgreSQL persistence works.
10. Confirm candidate and administrator permissions are enforced.
11. Confirm objective answers are scored correctly.
12. Confirm code submissions reach the isolated runner when configured.
13. Confirm hidden tests and reference answers remain protected.
14. Confirm the result dashboard displays stored assessment results.
15. Generate and verify the ZIP archive.

If a tool, external API, Docker daemon or execution environment is unavailable, state exactly which checks could not be run. Never claim that a build or test passed without actually running it.

## 22. README Requirements

The README must contain:
- Project overview.
- Feature list.
- Architecture diagram.
- Technology stack.
- Prerequisites.
- Quick-start instructions.
- Environment-variable reference.
- Docker setup.
- Local development setup.
- Database migration and seed instructions.
- Demo login details.
- Backend test commands.
- Frontend test commands.
- End-to-end test commands.
- API documentation URL.
- Question-bank import instructions.
- Instructions for adding new technologies.
- Instructions for configuring an AI provider.
- Instructions for configuring the online code runner.
- Troubleshooting.
- Security warnings and production-hardening requirements.

Provide commands for Windows PowerShell and Linux/macOS wherever practical.

## 23. Acceptance Criteria

The deliverable is accepted only when:

- The source project is present in the ZIP.
- Java and Spring Boot provide the backend.
- PostgreSQL stores application data persistently.
- The MVC/layered architecture is implemented and documented.
- Docker Compose provides a documented application startup path.
- Candidate, recruiter and administrator roles are functional.
- Experience can be entered freely.
- Resume and job description uploads are optional.
- Interview generation works without uploaded documents.
- Questions are filtered by role, skills, experience and difficulty.
- Objective assessments can be completed and scored.
- Coding challenges work through a language dropdown and code editor.
- Code execution uses a separate, restricted execution boundary.
- Behavioral assessments use structured rubrics.
- Assessment history and reports persist in PostgreSQL.
- Administrators can import and manage question banks.
- Question counts are real and auditable.
- Authentication, authorization and core validation tests exist.
- The README contains reproducible setup instructions.
- The ZIP file exists and its contents have been verified.

## 24. Execution Instructions for the Coding Agent

Work in implementation phases, but deliver the complete project rather than stopping at a plan.

Phase 1: Architecture, repository structure, database schema and configuration.

Phase 2: Authentication, user roles, profiles, skills and question management.

Phase 3: Personalized interview configuration and objective assessments.

Phase 4: Online IDE integration and secure code execution.

Phase 5: Behavioral assessments, scoring and reporting.

Phase 6: Recruiter and administrator dashboards.

Phase 7: Automated tests, security review and documentation.

Phase 8: Docker validation, final packaging and ZIP verification.

Create the files directly in the available project workspace. Run builds and tests wherever possible. Resolve compilation errors, broken imports, invalid migrations, missing dependencies and configuration issues rather than merely describing them.

If the complete implementation is too large for one generation pass, preserve a working project and continue in controlled increments. Do not replace unfinished modules with fake implementations while marking them complete.

Do not stop after generating architecture documentation or sample pages.

Final response:
- Provide a link to the generated `next-round-prep.zip`.
- Summarize the implemented features.
- Give the exact startup commands.
- List demo accounts and development-only credentials.
- State the number of real seeded questions by category.
- Report which builds, tests and Docker checks actually passed.
- Clearly disclose any unfinished features, unavailable integrations or unverified checks.


Recommended additions before generating the application
I recommend keeping these five requirements as non-negotiable:
1. Real functionality: Registration, login, assessments, IDE execution, scoring and reporting must work end to end.
2. Scalable question bank: Design for 1,000+ unique questions per skill, with bulk imports and measurable coverage. Populate the bank incrementally rather than relying on repetitive AI-generated questions.
3. Secure online IDE: Use an isolated code runner. Dockerizing the main application alone does not make arbitrary code execution safe.
4. No mandatory AI subscription: Core workflows must work without an LLM API key. AI features can be enabled separately.
5. Verified ZIP: The coding agent must actually create the ZIP, run available tests and report failures honestly.


Note - Except interviewer anybody can add questions.