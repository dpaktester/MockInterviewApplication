-- ===========================================================================
-- V14: Reference data - job families, roles, skill categories, skills,
--      aliases, technologies, role skill requirements and experience bands.
-- ---------------------------------------------------------------------------
-- Why this lives in db/migration and not db/seed
--   This is the taxonomy the product is *about* (spec 4, 5 and 6), not demo
--   content. Without it the setup wizard has no roles to offer and the skill
--   matcher has no dictionary, in production exactly as much as in dev. The
--   db/seed location, applied only by the dev and docker profiles, is for
--   demo accounts and sample questions, which production must never get.
--
-- Why every insert is keyed on a stable business code
--   Primary keys are generated, so later files cannot hard-code them. Each
--   insert resolves its parents with a sub-select on the natural key, which
--   also makes a statement readable without a lookup table in your head.
--
-- Why ON CONFLICT DO NOTHING
--   The taxonomy is administrator-editable at runtime (spec 4 and 6). If an
--   operator has already created "Java" by hand, this must neither fail the
--   migration nor silently overwrite their description.
-- ===========================================================================

-- --------------------------------------------------------------------------
-- Job families (spec 4)
-- --------------------------------------------------------------------------
INSERT INTO job_families (code, name, description, display_order) VALUES
    ('SOFTWARE_DEVELOPMENT', 'Software Development',
     'Application, API, backend, frontend and mobile engineering roles.', 10),
    ('QUALITY_ENGINEERING', 'Quality Engineering and Automation',
     'Manual QA, automation, SDET, performance and test architecture roles.', 20),
    ('DATABASE_AND_DATA', 'Database and Data',
     'Database development and administration, data engineering and ETL.', 30),
    ('BUSINESS_ANALYSIS', 'Business and Analysis',
     'Business, technical and systems analysis, requirements and product analysis.', 40),
    ('INFRASTRUCTURE_DELIVERY', 'Infrastructure and Delivery',
     'DevOps, SRE, cloud, platform, build/release and CI/CD engineering.', 50),
    ('SUPPORT_COMMUNICATIONS', 'Support and Communications',
     'Technical, application and production support, networking and telecom.', 60),
    ('LEADERSHIP', 'Leadership',
     'Technical and delivery leadership from team lead to director and VP.', 70)
ON CONFLICT (code) DO NOTHING;

-- --------------------------------------------------------------------------
-- Job roles (spec 4). display_order groups roles sensibly inside a family.
-- --------------------------------------------------------------------------
INSERT INTO job_roles (job_family_id, code, title, display_order)
SELECT f.id, v.code, v.title, v.display_order
FROM (VALUES
    -- Software Development
    ('SOFTWARE_DEVELOPMENT', 'BACKEND_DEVELOPER',       'Backend Developer',        10),
    ('SOFTWARE_DEVELOPMENT', 'FRONTEND_DEVELOPER',      'Frontend Developer',       20),
    ('SOFTWARE_DEVELOPMENT', 'FULLSTACK_DEVELOPER',     'Full-Stack Developer',     30),
    ('SOFTWARE_DEVELOPMENT', 'SOFTWARE_ENGINEER',       'Software Engineer',        40),
    ('SOFTWARE_DEVELOPMENT', 'API_DEVELOPER',           'API Developer',            50),
    ('SOFTWARE_DEVELOPMENT', 'MOBILE_DEVELOPER',        'Mobile Developer',         60),
    ('SOFTWARE_DEVELOPMENT', 'APPLICATION_DEVELOPER',   'Application Developer',    70),
    ('SOFTWARE_DEVELOPMENT', 'MICROSERVICES_DEVELOPER', 'Microservices Developer',  80),
    -- Quality Engineering and Automation
    ('QUALITY_ENGINEERING', 'MANUAL_QA_ENGINEER',      'Manual QA Engineer',         10),
    ('QUALITY_ENGINEERING', 'QA_ENGINEER',             'QA Engineer',                20),
    ('QUALITY_ENGINEERING', 'AUTOMATION_TEST_ENGINEER','Automation Test Engineer',   30),
    ('QUALITY_ENGINEERING', 'SDET',                    'SDET',                       40),
    ('QUALITY_ENGINEERING', 'PERFORMANCE_TEST_ENGINEER','Performance Test Engineer', 50),
    ('QUALITY_ENGINEERING', 'API_TEST_ENGINEER',       'API Test Engineer',          60),
    ('QUALITY_ENGINEERING', 'MOBILE_TEST_ENGINEER',    'Mobile Test Engineer',       70),
    ('QUALITY_ENGINEERING', 'TEST_ARCHITECT',          'Test Architect',             80),
    -- Database and Data
    ('DATABASE_AND_DATA', 'DATABASE_DEVELOPER',     'Database Developer',             10),
    ('DATABASE_AND_DATA', 'DBA',                    'Database Administrator (DBA)',   20),
    ('DATABASE_AND_DATA', 'SQL_DEVELOPER',          'SQL Developer',                  30),
    ('DATABASE_AND_DATA', 'DATA_ENGINEER',          'Data Engineer',                  40),
    ('DATABASE_AND_DATA', 'ETL_TESTING_ENGINEER',   'ETL Testing Engineer',           50),
    ('DATABASE_AND_DATA', 'DATA_QUALITY_ENGINEER',  'Data Quality Engineer',          60),
    -- Business and Analysis
    ('BUSINESS_ANALYSIS', 'BUSINESS_ANALYST',           'Business Analyst (BA)',          10),
    ('BUSINESS_ANALYSIS', 'TECHNICAL_BUSINESS_ANALYST', 'Technical Business Analyst',     20),
    ('BUSINESS_ANALYSIS', 'SYSTEMS_ANALYST',            'Systems Analyst',                30),
    ('BUSINESS_ANALYSIS', 'PRODUCT_ANALYST',            'Product or Requirements Analyst',40),
    -- Infrastructure and Delivery
    ('INFRASTRUCTURE_DELIVERY', 'DEVOPS_ENGINEER',          'DevOps Engineer',                   10),
    ('INFRASTRUCTURE_DELIVERY', 'SRE',                      'Site Reliability Engineer',         20),
    ('INFRASTRUCTURE_DELIVERY', 'CLOUD_ENGINEER',           'Cloud Engineer',                    30),
    ('INFRASTRUCTURE_DELIVERY', 'PLATFORM_ENGINEER',        'Platform Engineer',                 40),
    ('INFRASTRUCTURE_DELIVERY', 'BUILD_RELEASE_ENGINEER',   'Build and Release Engineer',        50),
    ('INFRASTRUCTURE_DELIVERY', 'CICD_ENGINEER',            'CI/CD Engineer',                    60),
    ('INFRASTRUCTURE_DELIVERY', 'INFRA_AUTOMATION_ENGINEER','Infrastructure Automation Engineer',70),
    -- Support and Communications
    ('SUPPORT_COMMUNICATIONS', 'TECHNICAL_SUPPORT_ENGINEER',  'Technical Support Engineer',     10),
    ('SUPPORT_COMMUNICATIONS', 'APPLICATION_SUPPORT_ENGINEER','Application Support Engineer',   20),
    ('SUPPORT_COMMUNICATIONS', 'PRODUCTION_SUPPORT_ENGINEER', 'Production Support Engineer',    30),
    ('SUPPORT_COMMUNICATIONS', 'L1_SUPPORT_ENGINEER',         'L1 Support Engineer',            40),
    ('SUPPORT_COMMUNICATIONS', 'L2_SUPPORT_ENGINEER',         'L2 Support Engineer',            50),
    ('SUPPORT_COMMUNICATIONS', 'L3_SUPPORT_ENGINEER',         'L3 Support Engineer',            60),
    ('SUPPORT_COMMUNICATIONS', 'NETWORK_SUPPORT_ENGINEER',    'Network Support Engineer',       70),
    ('SUPPORT_COMMUNICATIONS', 'TELECOM_ENGINEER',            'Telecom Engineer',               80),
    ('SUPPORT_COMMUNICATIONS', 'TELECOM_TEST_ENGINEER',       'Telecommunications Test Engineer',90),
    ('SUPPORT_COMMUNICATIONS', 'TECHNICAL_OPERATIONS_ENGINEER','Technical Operations Engineer',100),
    -- Leadership
    ('LEADERSHIP', 'TECHNICAL_LEAD',       'Technical Lead',        10),
    ('LEADERSHIP', 'QA_LEAD',              'QA Lead',               20),
    ('LEADERSHIP', 'ENGINEERING_MANAGER',  'Engineering Manager',   30),
    ('LEADERSHIP', 'PRINCIPAL_ENGINEER',   'Principal Engineer',    40),
    ('LEADERSHIP', 'PRINCIPAL_CONSULTANT', 'Principal Consultant',  50),
    ('LEADERSHIP', 'DELIVERY_MANAGER',     'Delivery Manager',      60),
    ('LEADERSHIP', 'DELIVERY_HEAD',        'Delivery Head',         70),
    ('LEADERSHIP', 'GENERAL_MANAGER',      'General Manager',       80),
    ('LEADERSHIP', 'DIRECTOR',             'Director',              90),
    ('LEADERSHIP', 'VICE_PRESIDENT',       'Vice President (VP)',  100)
) AS v (family_code, code, title, display_order)
JOIN job_families f ON f.code = v.family_code
ON CONFLICT (code) DO NOTHING;

-- --------------------------------------------------------------------------
-- Skill categories (spec 6)
-- --------------------------------------------------------------------------
INSERT INTO skill_categories (code, name, description, display_order) VALUES
    ('PROGRAMMING_LANGUAGES', 'Programming Languages', 'General-purpose and scripting languages.', 10),
    ('FRONTEND',              'Frontend Development',  'Browser platform, frameworks and UI quality.', 20),
    ('BACKEND',               'Backend Development',   'Server-side frameworks, APIs and distributed systems.', 30),
    ('QA_AUTOMATION',         'QA, Automation and SDET','Testing theory, tooling and automation frameworks.', 40),
    ('DATABASES',             'Databases',             'Relational and NoSQL engines, design and tuning.', 50),
    ('DEVOPS_CLOUD',          'DevOps, Cloud and Delivery','Source control, CI/CD, containers, cloud and observability.', 60),
    ('BUSINESS_ANALYSIS',     'Business Analysis',     'Requirements, process modelling and agile delivery practice.', 70),
    ('DBA_DATA_ENGINEERING',  'DBA and Data Engineering','Administration, pipelines, warehousing and data quality.', 80),
    ('TELECOM_NETWORK',       'Telecom and Network Engineering','Protocols, routing, voice and mobile core fundamentals.', 90),
    ('TECHNICAL_SUPPORT',     'Technical Support',     'Diagnostics, incident process and customer communication.', 100),
    ('ARCHITECTURE_LEADERSHIP','Architecture, Leadership and Delivery','System design, engineering practice and delivery governance.', 110)
ON CONFLICT (code) DO NOTHING;

-- --------------------------------------------------------------------------
-- Skills (spec 6)
-- ---------------------------------------------------------------------------
-- target_question_count is the per-skill goal from spec 8. It defaults to
-- 1000 at the column level and is left at that default here: the coverage
-- report is supposed to show an honest shortfall, not a target lowered to
-- match the seed.
-- --------------------------------------------------------------------------
INSERT INTO skills (skill_category_id, code, name, display_order)
SELECT c.id, v.code, v.name, v.display_order
FROM (VALUES
    -- Programming Languages
    ('PROGRAMMING_LANGUAGES', 'JAVA',        'Java',        10),
    ('PROGRAMMING_LANGUAGES', 'CSHARP',      'C#',          20),
    ('PROGRAMMING_LANGUAGES', 'DOTNET',      '.NET',        30),
    ('PROGRAMMING_LANGUAGES', 'PYTHON',      'Python',      40),
    ('PROGRAMMING_LANGUAGES', 'JAVASCRIPT',  'JavaScript',  50),
    ('PROGRAMMING_LANGUAGES', 'TYPESCRIPT',  'TypeScript',  60),
    ('PROGRAMMING_LANGUAGES', 'C_LANG',      'C',           70),
    ('PROGRAMMING_LANGUAGES', 'CPP',         'C++',         80),
    ('PROGRAMMING_LANGUAGES', 'GO',          'Go',          90),
    ('PROGRAMMING_LANGUAGES', 'PHP',         'PHP',        100),
    ('PROGRAMMING_LANGUAGES', 'RUBY',        'Ruby',       110),
    ('PROGRAMMING_LANGUAGES', 'KOTLIN',      'Kotlin',     120),
    ('PROGRAMMING_LANGUAGES', 'SWIFT',       'Swift',      130),
    ('PROGRAMMING_LANGUAGES', 'BASH',        'Bash',       140),
    ('PROGRAMMING_LANGUAGES', 'POWERSHELL',  'PowerShell', 150),

    -- Frontend Development
    ('FRONTEND', 'HTML5',                'HTML5',                 10),
    ('FRONTEND', 'CSS3',                 'CSS3',                  20),
    ('FRONTEND', 'REACT',                'React',                 30),
    ('FRONTEND', 'ANGULAR',              'Angular',               40),
    ('FRONTEND', 'VUE',                  'Vue',                   50),
    ('FRONTEND', 'NEXTJS',               'Next.js',               60),
    ('FRONTEND', 'BROWSER_FUNDAMENTALS', 'Browser Fundamentals',  70),
    ('FRONTEND', 'RESPONSIVE_DESIGN',    'Responsive Design',     80),
    ('FRONTEND', 'ACCESSIBILITY',        'Accessibility',         90),
    ('FRONTEND', 'FRONTEND_TESTING',     'Frontend Testing',     100),
    ('FRONTEND', 'WEB_PERFORMANCE',      'Web Performance',      110),
    ('FRONTEND', 'STATE_MANAGEMENT',     'State Management',     120),

    -- Backend Development
    ('BACKEND', 'SPRING_BOOT',         'Spring Boot',                        10),
    ('BACKEND', 'SPRING_MVC',          'Spring MVC',                         20),
    ('BACKEND', 'SPRING_SECURITY',     'Spring Security',                    30),
    ('BACKEND', 'SPRING_DATA_JPA',     'Spring Data JPA',                    40),
    ('BACKEND', 'ASPNET_CORE',         'ASP.NET Core',                       50),
    ('BACKEND', 'DJANGO',              'Django',                             60),
    ('BACKEND', 'FASTAPI',             'FastAPI',                            70),
    ('BACKEND', 'FLASK',               'Flask',                              80),
    ('BACKEND', 'NODEJS',              'Node.js',                            90),
    ('BACKEND', 'EXPRESS',             'Express',                           100),
    ('BACKEND', 'NESTJS',              'NestJS',                            110),
    ('BACKEND', 'REST_API',            'REST APIs',                         120),
    ('BACKEND', 'GRAPHQL',             'GraphQL',                           130),
    ('BACKEND', 'AUTHN_AUTHZ',         'Authentication and Authorization',  140),
    ('BACKEND', 'MICROSERVICES',       'Microservices',                     150),
    ('BACKEND', 'DISTRIBUTED_SYSTEMS', 'Distributed Systems',               160),
    ('BACKEND', 'MESSAGING_EDA',       'Messaging and Event-Driven Architecture', 170),
    ('BACKEND', 'CACHING',             'Caching',                           180),
    ('BACKEND', 'API_SECURITY',        'API Security',                      190),
    ('BACKEND', 'PERFORMANCE_SCALABILITY', 'Performance and Scalability',   200),

    -- QA, Automation and SDET
    ('QA_AUTOMATION', 'TESTING_FUNDAMENTALS',   'Testing Fundamentals',      10),
    ('QA_AUTOMATION', 'SDLC_STLC',              'SDLC and STLC',             20),
    ('QA_AUTOMATION', 'TEST_DESIGN_TECHNIQUES', 'Test Design Techniques',    30),
    ('QA_AUTOMATION', 'BOUNDARY_VALUE_ANALYSIS','Boundary Value Analysis',   40),
    ('QA_AUTOMATION', 'EQUIVALENCE_PARTITIONING','Equivalence Partitioning', 50),
    ('QA_AUTOMATION', 'DECISION_TABLES',        'Decision Tables',           60),
    ('QA_AUTOMATION', 'STATE_TRANSITION_TESTING','State Transition Testing', 70),
    ('QA_AUTOMATION', 'EXPLORATORY_TESTING',    'Exploratory Testing',       80),
    ('QA_AUTOMATION', 'REGRESSION_TESTING',     'Regression Testing',        90),
    ('QA_AUTOMATION', 'SMOKE_SANITY_TESTING',   'Smoke and Sanity Testing', 100),
    ('QA_AUTOMATION', 'SELENIUM',               'Selenium WebDriver',       110),
    ('QA_AUTOMATION', 'JAVA_SELENIUM',          'Java with Selenium',       120),
    ('QA_AUTOMATION', 'PLAYWRIGHT',             'Playwright',               130),
    ('QA_AUTOMATION', 'CYPRESS',                'Cypress',                  140),
    ('QA_AUTOMATION', 'APPIUM',                 'Appium',                   150),
    ('QA_AUTOMATION', 'REST_ASSURED',           'REST Assured',             160),
    ('QA_AUTOMATION', 'POSTMAN',                'Postman',                  170),
    ('QA_AUTOMATION', 'API_AUTOMATION',         'API Automation',           180),
    ('QA_AUTOMATION', 'CONTRACT_TESTING',       'Contract Testing',         190),
    ('QA_AUTOMATION', 'TESTNG',                 'TestNG',                   200),
    ('QA_AUTOMATION', 'JUNIT',                  'JUnit',                    210),
    ('QA_AUTOMATION', 'PYTEST',                 'pytest',                   220),
    ('QA_AUTOMATION', 'CUCUMBER_BDD',           'Cucumber and BDD',         230),
    ('QA_AUTOMATION', 'PAGE_OBJECT_MODEL',      'Page Object Model',        240),
    ('QA_AUTOMATION', 'DATA_DRIVEN_TESTING',    'Data-Driven Testing',      250),
    ('QA_AUTOMATION', 'FRAMEWORK_ARCHITECTURE', 'Framework Architecture',   260),
    ('QA_AUTOMATION', 'FLAKY_TEST_DIAGNOSIS',   'Flaky-Test Diagnosis',     270),
    ('QA_AUTOMATION', 'PARALLEL_EXECUTION',     'Parallel Execution',       280),
    ('QA_AUTOMATION', 'TEST_REPORTING',         'Test Reporting',           290),
    ('QA_AUTOMATION', 'ALLURE',                 'Allure',                   300),
    ('QA_AUTOMATION', 'JMETER',                 'JMeter',                   310),
    ('QA_AUTOMATION', 'K6',                     'k6',                       320),
    ('QA_AUTOMATION', 'SECURITY_TESTING',       'Security Testing Fundamentals', 330),
    ('QA_AUTOMATION', 'ACCESSIBILITY_TESTING',  'Accessibility Testing',    340),
    ('QA_AUTOMATION', 'CROSS_BROWSER_TESTING',  'Mobile and Cross-Browser Testing', 350),
    ('QA_AUTOMATION', 'CI_INTEGRATED_TESTING',  'CI-Integrated Automated Testing',  360),

    -- Databases
    ('DATABASES', 'SQL',                'SQL',                 10),
    ('DATABASES', 'POSTGRESQL',         'PostgreSQL',          20),
    ('DATABASES', 'MYSQL',              'MySQL',               30),
    ('DATABASES', 'SQL_SERVER',         'SQL Server',          40),
    ('DATABASES', 'ORACLE_DB',          'Oracle Database',     50),
    ('DATABASES', 'MONGODB',            'MongoDB',             60),
    ('DATABASES', 'REDIS',              'Redis',               70),
    ('DATABASES', 'ELASTICSEARCH',      'Elasticsearch',       80),
    ('DATABASES', 'DYNAMODB',           'DynamoDB',            90),
    ('DATABASES', 'CASSANDRA',          'Cassandra',          100),
    ('DATABASES', 'DATABASE_DESIGN',    'Database Design',    110),
    ('DATABASES', 'NORMALIZATION',      'Normalization',      120),
    ('DATABASES', 'INDEXING',           'Indexing',           130),
    ('DATABASES', 'JOINS',              'Joins',              140),
    ('DATABASES', 'TRANSACTIONS',       'Transactions',       150),
    ('DATABASES', 'ISOLATION_LEVELS',   'Isolation Levels',   160),
    ('DATABASES', 'QUERY_OPTIMIZATION', 'Query Optimization', 170),
    ('DATABASES', 'EXECUTION_PLANS',    'Execution Plans',    180),
    ('DATABASES', 'STORED_PROCEDURES',  'Stored Procedures',  190),
    ('DATABASES', 'FUNCTIONS_TRIGGERS', 'Functions and Triggers', 200),
    ('DATABASES', 'BACKUP_RECOVERY',    'Backup and Recovery',210),
    ('DATABASES', 'REPLICATION',        'Replication',        220),
    ('DATABASES', 'HIGH_AVAILABILITY',  'High Availability',  230),
    ('DATABASES', 'DATABASE_SECURITY',  'Database Security',  240),
    ('DATABASES', 'NOSQL_MODELING',     'NoSQL Data Modeling',250),

    -- DevOps, Cloud and Delivery
    ('DEVOPS_CLOUD', 'GIT',                  'Git',                     10),
    ('DEVOPS_CLOUD', 'GITHUB',               'GitHub',                  20),
    ('DEVOPS_CLOUD', 'GITLAB',               'GitLab',                  30),
    ('DEVOPS_CLOUD', 'BITBUCKET',            'Bitbucket',               40),
    ('DEVOPS_CLOUD', 'GITHUB_ACTIONS',       'GitHub Actions',          50),
    ('DEVOPS_CLOUD', 'JENKINS',              'Jenkins',                 60),
    ('DEVOPS_CLOUD', 'GITLAB_CI',            'GitLab CI/CD',            70),
    ('DEVOPS_CLOUD', 'AZURE_DEVOPS',         'Azure DevOps',            80),
    ('DEVOPS_CLOUD', 'MAVEN',                'Maven',                   90),
    ('DEVOPS_CLOUD', 'GRADLE',               'Gradle',                 100),
    ('DEVOPS_CLOUD', 'DOCKER',               'Docker',                 110),
    ('DEVOPS_CLOUD', 'DOCKER_COMPOSE',       'Docker Compose',         120),
    ('DEVOPS_CLOUD', 'KUBERNETES',           'Kubernetes',             130),
    ('DEVOPS_CLOUD', 'HELM',                 'Helm',                   140),
    ('DEVOPS_CLOUD', 'TERRAFORM',            'Terraform',              150),
    ('DEVOPS_CLOUD', 'ANSIBLE',              'Ansible',                160),
    ('DEVOPS_CLOUD', 'LINUX',                'Linux',                  170),
    ('DEVOPS_CLOUD', 'NETWORKING',           'Networking',             180),
    ('DEVOPS_CLOUD', 'NGINX',                'Nginx',                  190),
    ('DEVOPS_CLOUD', 'AWS',                  'AWS',                    200),
    ('DEVOPS_CLOUD', 'AZURE',                'Microsoft Azure',        210),
    ('DEVOPS_CLOUD', 'GCP',                  'Google Cloud',           220),
    ('DEVOPS_CLOUD', 'CICD_PIPELINES',       'CI/CD Pipelines',        230),
    ('DEVOPS_CLOUD', 'IAC',                  'Infrastructure as Code', 240),
    ('DEVOPS_CLOUD', 'SECRETS_MANAGEMENT',   'Secrets Management',     250),
    ('DEVOPS_CLOUD', 'OBSERVABILITY',        'Monitoring and Observability', 260),
    ('DEVOPS_CLOUD', 'PROMETHEUS',           'Prometheus',             270),
    ('DEVOPS_CLOUD', 'GRAFANA',              'Grafana',                280),
    ('DEVOPS_CLOUD', 'OPENTELEMETRY',        'OpenTelemetry',          290),
    ('DEVOPS_CLOUD', 'LOG_AGGREGATION',      'Log Aggregation',        300),
    ('DEVOPS_CLOUD', 'INCIDENT_RESPONSE',    'Incident Response',      310),
    ('DEVOPS_CLOUD', 'DEPLOYMENT_STRATEGIES','Deployment Strategies',  320),
    ('DEVOPS_CLOUD', 'ROLLBACK_DR',          'Rollback and Disaster Recovery', 330),

    -- Business Analysis
    ('BUSINESS_ANALYSIS', 'REQUIREMENTS_GATHERING',  'Requirements Gathering',   10),
    ('BUSINESS_ANALYSIS', 'STAKEHOLDER_MANAGEMENT',  'Stakeholder Management',   20),
    ('BUSINESS_ANALYSIS', 'BRD_FRD_SRS',             'BRD, FRD and SRS',         30),
    ('BUSINESS_ANALYSIS', 'USER_STORIES',            'User Stories',             40),
    ('BUSINESS_ANALYSIS', 'ACCEPTANCE_CRITERIA',     'Acceptance Criteria',      50),
    ('BUSINESS_ANALYSIS', 'USE_CASES',               'Use Cases',                60),
    ('BUSINESS_ANALYSIS', 'BPMN',                    'BPMN',                     70),
    ('BUSINESS_ANALYSIS', 'UML',                     'UML',                      80),
    ('BUSINESS_ANALYSIS', 'PROCESS_MAPPING',         'Process Mapping',          90),
    ('BUSINESS_ANALYSIS', 'GAP_ANALYSIS',            'Gap Analysis',            100),
    ('BUSINESS_ANALYSIS', 'AGILE_SCRUM',             'Agile and Scrum',         110),
    ('BUSINESS_ANALYSIS', 'BACKLOG_REFINEMENT',      'Backlog Refinement',      120),
    ('BUSINESS_ANALYSIS', 'JIRA_CONFLUENCE',         'Jira and Confluence',     130),
    ('BUSINESS_ANALYSIS', 'UAT',                     'UAT',                     140),
    ('BUSINESS_ANALYSIS', 'TRACEABILITY_MATRICES',   'Traceability Matrices',   150),
    ('BUSINESS_ANALYSIS', 'RISK_IMPACT_ANALYSIS',    'Risk and Impact Analysis',160),
    ('BUSINESS_ANALYSIS', 'SQL_REPORTING',           'SQL and Reporting Fundamentals', 170),

    -- DBA and Data Engineering
    ('DBA_DATA_ENGINEERING', 'DATABASE_ADMINISTRATION','Database Administration', 10),
    ('DBA_DATA_ENGINEERING', 'PERFORMANCE_TUNING',    'Performance Tuning',       20),
    ('DBA_DATA_ENGINEERING', 'DB_MONITORING',         'Database Monitoring',      30),
    ('DBA_DATA_ENGINEERING', 'BACKUP_RESTORE',        'Backup and Restore',       40),
    ('DBA_DATA_ENGINEERING', 'DB_REPLICATION',        'Database Replication',     50),
    ('DBA_DATA_ENGINEERING', 'DISASTER_RECOVERY',     'Disaster Recovery',        60),
    ('DBA_DATA_ENGINEERING', 'DATABASE_MIGRATIONS',   'Database Migrations',      70),
    ('DBA_DATA_ENGINEERING', 'DB_SECURITY_PERMISSIONS','Security and Permissions',80),
    ('DBA_DATA_ENGINEERING', 'ETL_ELT',               'ETL/ELT',                  90),
    ('DBA_DATA_ENGINEERING', 'DATA_PIPELINES',        'Data Pipelines',          100),
    ('DBA_DATA_ENGINEERING', 'DATA_WAREHOUSING',      'Data Warehousing',        110),
    ('DBA_DATA_ENGINEERING', 'DATA_MODELING',         'Data Modeling',           120),
    ('DBA_DATA_ENGINEERING', 'DATA_QUALITY',          'Data Quality',            130),
    ('DBA_DATA_ENGINEERING', 'ORCHESTRATION',         'Scheduling and Orchestration', 140),

    -- Telecom and Network Engineering
    ('TELECOM_NETWORK', 'TCP_IP',                 'TCP/IP',                   10),
    ('TELECOM_NETWORK', 'DNS',                    'DNS',                      20),
    ('TELECOM_NETWORK', 'DHCP',                   'DHCP',                     30),
    ('TELECOM_NETWORK', 'ROUTING_SWITCHING',      'Routing and Switching',    40),
    ('TELECOM_NETWORK', 'VLANS',                  'VLANs',                    50),
    ('TELECOM_NETWORK', 'FIREWALLS',              'Firewalls',                60),
    ('TELECOM_NETWORK', 'VPNS',                   'VPNs',                     70),
    ('TELECOM_NETWORK', 'OSI_MODEL',              'OSI Model',                80),
    ('TELECOM_NETWORK', 'SIP',                    'SIP',                      90),
    ('TELECOM_NETWORK', 'VOIP',                   'VoIP',                    100),
    ('TELECOM_NETWORK', 'IMS',                    'IMS Fundamentals',        110),
    ('TELECOM_NETWORK', 'LTE_5G',                 'LTE and 5G Fundamentals', 120),
    ('TELECOM_NETWORK', 'TELECOM_PROTOCOLS',      'Telecom Protocols',       130),
    ('TELECOM_NETWORK', 'PACKET_CAPTURE',         'Packet Capture and Analysis', 140),
    ('TELECOM_NETWORK', 'NETWORK_TROUBLESHOOTING','Network Troubleshooting', 150),
    ('TELECOM_NETWORK', 'SERVICE_AVAILABILITY',   'Service Availability',    160),
    ('TELECOM_NETWORK', 'INCIDENT_DIAGNOSIS',     'Incident Diagnosis',      170),

    -- Technical Support
    ('TECHNICAL_SUPPORT', 'TROUBLESHOOTING_METHODOLOGY','Troubleshooting Methodology', 10),
    ('TECHNICAL_SUPPORT', 'WINDOWS_LINUX_FUNDAMENTALS','Windows and Linux Fundamentals', 20),
    ('TECHNICAL_SUPPORT', 'NETWORKING_FUNDAMENTALS',  'Networking Fundamentals',   30),
    ('TECHNICAL_SUPPORT', 'OS_DIAGNOSTICS',           'Operating System Diagnostics', 40),
    ('TECHNICAL_SUPPORT', 'LOG_ERROR_ANALYSIS',       'Logs and Error Analysis',   50),
    ('TECHNICAL_SUPPORT', 'TICKET_MANAGEMENT',        'Ticket Management',         60),
    ('TECHNICAL_SUPPORT', 'ITSM_PROCESSES',           'Incident, Problem and Change Management', 70),
    ('TECHNICAL_SUPPORT', 'SLA_ESCALATION',           'SLA and Escalation',        80),
    ('TECHNICAL_SUPPORT', 'ITIL',                     'ITIL Fundamentals',         90),
    ('TECHNICAL_SUPPORT', 'APPLICATION_TROUBLESHOOTING','Application Troubleshooting', 100),
    ('TECHNICAL_SUPPORT', 'SQL_TROUBLESHOOTING',      'SQL Troubleshooting',      110),
    ('TECHNICAL_SUPPORT', 'CUSTOMER_COMMUNICATION',   'Customer Communication',   120),
    ('TECHNICAL_SUPPORT', 'ROOT_CAUSE_ANALYSIS',      'Root Cause Analysis',      130),
    ('TECHNICAL_SUPPORT', 'KB_DOCUMENTATION',         'Knowledge-Base Documentation', 140),

    -- Architecture, Leadership and Delivery
    ('ARCHITECTURE_LEADERSHIP', 'SYSTEM_DESIGN',          'System Design',             10),
    ('ARCHITECTURE_LEADERSHIP', 'ARCHITECTURE_TRADEOFFS', 'Architecture Trade-offs',   20),
    ('ARCHITECTURE_LEADERSHIP', 'DESIGN_PATTERNS',        'Design Patterns',           30),
    ('ARCHITECTURE_LEADERSHIP', 'SOLID_PRINCIPLES',       'SOLID Principles',          40),
    ('ARCHITECTURE_LEADERSHIP', 'RELIABILITY_SCALABILITY','Reliability and Scalability',50),
    ('ARCHITECTURE_LEADERSHIP', 'TECHNICAL_DEBT',         'Technical Debt',            60),
    ('ARCHITECTURE_LEADERSHIP', 'ESTIMATION_PLANNING',    'Estimation and Planning',   70),
    ('ARCHITECTURE_LEADERSHIP', 'CODE_REVIEW',            'Code Review',               80),
    ('ARCHITECTURE_LEADERSHIP', 'MENTORING',              'Mentoring',                 90),
    ('ARCHITECTURE_LEADERSHIP', 'STAKEHOLDER_COMMUNICATION','Stakeholder Communication',100),
    ('ARCHITECTURE_LEADERSHIP', 'RISK_MANAGEMENT',        'Risk Management',          110),
    ('ARCHITECTURE_LEADERSHIP', 'DELIVERY_GOVERNANCE',    'Delivery Governance',      120),
    ('ARCHITECTURE_LEADERSHIP', 'BUDGET_RESOURCE_PLANNING','Budget and Resource Planning',130),
    ('ARCHITECTURE_LEADERSHIP', 'CONFLICT_RESOLUTION',    'Conflict Resolution',      140),
    ('ARCHITECTURE_LEADERSHIP', 'INCIDENT_LEADERSHIP',    'Incident Leadership',      150),
    ('ARCHITECTURE_LEADERSHIP', 'BUSINESS_STRATEGY',      'Business Outcomes and Strategy', 160)
) AS v (category_code, code, name, display_order)
JOIN skill_categories c ON c.code = v.category_code
ON CONFLICT (code) DO NOTHING;

-- --------------------------------------------------------------------------
-- Skill aliases
-- ---------------------------------------------------------------------------
-- These exist for resume and job-description matching. Only aliases that are
-- unambiguous in a technical document are listed: "C" and "Go" are common
-- English words and are deliberately matched by name only, never by a looser
-- alias, because a false positive costs the candidate more than a miss.
-- --------------------------------------------------------------------------
INSERT INTO skill_aliases (skill_id, alias)
SELECT s.id, v.alias
FROM (VALUES
    ('JAVASCRIPT',      'JS'),
    ('JAVASCRIPT',      'ECMAScript'),
    ('TYPESCRIPT',      'TS'),
    ('CSHARP',          'C Sharp'),
    ('CSHARP',          'CSharp'),
    ('DOTNET',          'dot net'),
    ('DOTNET',          'ASP.NET'),
    ('POSTGRESQL',      'Postgres'),
    ('POSTGRESQL',      'PSQL'),
    ('SQL_SERVER',      'MSSQL'),
    ('SQL_SERVER',      'T-SQL'),
    ('ORACLE_DB',       'PL/SQL'),
    ('MONGODB',         'Mongo'),
    ('KUBERNETES',      'K8s'),
    ('DOCKER_COMPOSE',  'compose'),
    ('GITHUB_ACTIONS',  'GH Actions'),
    ('AWS',             'Amazon Web Services'),
    ('AZURE',           'Azure'),
    ('GCP',             'Google Cloud Platform'),
    ('NODEJS',          'Node'),
    ('SPRING_BOOT',     'SpringBoot'),
    ('SPRING_DATA_JPA', 'JPA'),
    ('SPRING_DATA_JPA', 'Hibernate'),
    ('REST_API',        'RESTful'),
    ('REST_ASSURED',    'RestAssured'),
    ('SELENIUM',        'Selenium'),
    ('CUCUMBER_BDD',    'Cucumber'),
    ('CUCUMBER_BDD',    'Gherkin'),
    ('AGILE_SCRUM',     'Scrum'),
    ('BUSINESS_ANALYST','BA'),
    ('OBSERVABILITY',   'Monitoring'),
    ('IAC',             'Infrastructure-as-Code'),
    ('CICD_PIPELINES',  'CI/CD'),
    ('JMETER',          'Apache JMeter'),
    ('ELASTICSEARCH',   'ELK')
) AS v (skill_code, alias)
JOIN skills s ON s.code = v.skill_code
WHERE NOT EXISTS (
    SELECT 1 FROM skill_aliases existing WHERE lower(existing.alias) = lower(v.alias)
);

-- --------------------------------------------------------------------------
-- Technologies: concrete products under a parent skill.
-- --------------------------------------------------------------------------
INSERT INTO technologies (skill_id, code, name, vendor)
SELECT s.id, v.code, v.name, v.vendor
FROM (VALUES
    ('JAVA',        'TECH_OPENJDK',      'OpenJDK',            'Eclipse Adoptium'),
    ('JAVA',        'TECH_SPRING_FRAMEWORK','Spring Framework','VMware'),
    ('DOTNET',      'TECH_DOTNET_8',     '.NET 8',             'Microsoft'),
    ('PYTHON',      'TECH_CPYTHON',      'CPython',            'Python Software Foundation'),
    ('POSTGRESQL',  'TECH_POSTGRES_16',  'PostgreSQL 16',      'PostgreSQL Global Development Group'),
    ('MYSQL',       'TECH_MYSQL_8',      'MySQL 8',            'Oracle'),
    ('SQL_SERVER',  'TECH_MSSQL_2022',   'SQL Server 2022',    'Microsoft'),
    ('ORACLE_DB',   'TECH_ORACLE_19C',   'Oracle Database 19c','Oracle'),
    ('DOCKER',      'TECH_DOCKER_ENGINE','Docker Engine',      'Docker, Inc.'),
    ('KUBERNETES',  'TECH_K8S',          'Kubernetes',         'CNCF'),
    ('JENKINS',     'TECH_JENKINS',      'Jenkins',            'CD Foundation'),
    ('GITHUB_ACTIONS','TECH_GH_ACTIONS', 'GitHub Actions',     'GitHub'),
    ('SELENIUM',    'TECH_SELENIUM_4',   'Selenium 4',         'Selenium Project'),
    ('PLAYWRIGHT',  'TECH_PLAYWRIGHT',   'Playwright',         'Microsoft'),
    ('JMETER',      'TECH_JMETER',       'Apache JMeter',      'Apache Software Foundation'),
    ('PROMETHEUS',  'TECH_PROMETHEUS',   'Prometheus',         'CNCF'),
    ('GRAFANA',     'TECH_GRAFANA',      'Grafana',            'Grafana Labs'),
    ('TERRAFORM',   'TECH_TERRAFORM',    'Terraform',          'HashiCorp'),
    ('REACT',       'TECH_REACT_18',     'React 18',           'Meta'),
    ('ANGULAR',     'TECH_ANGULAR',      'Angular',            'Google')
) AS v (skill_code, code, name, vendor)
JOIN skills s ON s.code = v.skill_code
ON CONFLICT (code) DO NOTHING;

-- --------------------------------------------------------------------------
-- Role skill requirements
-- ---------------------------------------------------------------------------
-- These drive the wizard's default skill suggestions and the selection
-- engine's weighting. CORE skills are the ones a candidate for the role is
-- expected to be examined on; SECONDARY skills broaden the paper without
-- dominating it. Not every seeded role has requirements yet - a role with
-- none still works, it simply offers no suggestions - and the set below
-- covers the roles the demo data can actually examine.
-- --------------------------------------------------------------------------
INSERT INTO role_skill_requirements (job_role_id, skill_id, importance, min_proficiency, weight)
SELECT r.id, s.id, v.importance, v.min_proficiency, v.weight
FROM (VALUES
    ('BACKEND_DEVELOPER', 'JAVA',             'CORE',      'INTERMEDIATE', 1.50),
    ('BACKEND_DEVELOPER', 'SPRING_BOOT',      'CORE',      'INTERMEDIATE', 1.50),
    ('BACKEND_DEVELOPER', 'REST_API',         'CORE',      'INTERMEDIATE', 1.25),
    ('BACKEND_DEVELOPER', 'SQL',              'CORE',      'INTERMEDIATE', 1.25),
    ('BACKEND_DEVELOPER', 'POSTGRESQL',       'SECONDARY', 'BEGINNER',     1.00),
    ('BACKEND_DEVELOPER', 'MICROSERVICES',    'SECONDARY', 'BEGINNER',     1.00),
    ('BACKEND_DEVELOPER', 'DOCKER',           'SECONDARY', 'BEGINNER',     0.75),
    ('BACKEND_DEVELOPER', 'SYSTEM_DESIGN',    'SECONDARY', 'BEGINNER',     1.00),

    ('FRONTEND_DEVELOPER', 'JAVASCRIPT',      'CORE',      'INTERMEDIATE', 1.50),
    ('FRONTEND_DEVELOPER', 'TYPESCRIPT',      'CORE',      'INTERMEDIATE', 1.25),
    ('FRONTEND_DEVELOPER', 'REACT',           'CORE',      'INTERMEDIATE', 1.50),
    ('FRONTEND_DEVELOPER', 'HTML5',           'CORE',      'INTERMEDIATE', 1.00),
    ('FRONTEND_DEVELOPER', 'CSS3',            'CORE',      'INTERMEDIATE', 1.00),
    ('FRONTEND_DEVELOPER', 'ACCESSIBILITY',   'SECONDARY', 'BEGINNER',     0.75),
    ('FRONTEND_DEVELOPER', 'WEB_PERFORMANCE', 'SECONDARY', 'BEGINNER',     0.75),

    ('FULLSTACK_DEVELOPER', 'JAVASCRIPT',     'CORE',      'INTERMEDIATE', 1.25),
    ('FULLSTACK_DEVELOPER', 'REACT',          'CORE',      'INTERMEDIATE', 1.25),
    ('FULLSTACK_DEVELOPER', 'JAVA',           'CORE',      'INTERMEDIATE', 1.25),
    ('FULLSTACK_DEVELOPER', 'REST_API',       'CORE',      'INTERMEDIATE', 1.25),
    ('FULLSTACK_DEVELOPER', 'SQL',            'CORE',      'INTERMEDIATE', 1.00),

    ('SOFTWARE_ENGINEER', 'JAVA',             'CORE',      'INTERMEDIATE', 1.25),
    ('SOFTWARE_ENGINEER', 'PYTHON',           'SECONDARY', 'BEGINNER',     1.00),
    ('SOFTWARE_ENGINEER', 'SQL',              'CORE',      'INTERMEDIATE', 1.00),
    ('SOFTWARE_ENGINEER', 'DESIGN_PATTERNS',  'SECONDARY', 'BEGINNER',     1.00),
    ('SOFTWARE_ENGINEER', 'SOLID_PRINCIPLES', 'SECONDARY', 'BEGINNER',     1.00),

    ('API_DEVELOPER', 'REST_API',             'CORE',      'ADVANCED',     1.50),
    ('API_DEVELOPER', 'API_SECURITY',         'CORE',      'INTERMEDIATE', 1.25),
    ('API_DEVELOPER', 'AUTHN_AUTHZ',          'CORE',      'INTERMEDIATE', 1.25),
    ('API_DEVELOPER', 'GRAPHQL',              'SECONDARY', 'BEGINNER',     0.75),

    ('MICROSERVICES_DEVELOPER', 'MICROSERVICES',      'CORE', 'ADVANCED',     1.50),
    ('MICROSERVICES_DEVELOPER', 'DISTRIBUTED_SYSTEMS','CORE', 'INTERMEDIATE', 1.25),
    ('MICROSERVICES_DEVELOPER', 'MESSAGING_EDA',      'CORE', 'INTERMEDIATE', 1.25),
    ('MICROSERVICES_DEVELOPER', 'KUBERNETES',    'SECONDARY', 'BEGINNER',     1.00),

    ('QA_ENGINEER', 'TESTING_FUNDAMENTALS',   'CORE',      'INTERMEDIATE', 1.50),
    ('QA_ENGINEER', 'TEST_DESIGN_TECHNIQUES', 'CORE',      'INTERMEDIATE', 1.50),
    ('QA_ENGINEER', 'SDLC_STLC',              'CORE',      'INTERMEDIATE', 1.00),
    ('QA_ENGINEER', 'REGRESSION_TESTING',     'SECONDARY', 'BEGINNER',     1.00),
    ('QA_ENGINEER', 'SQL',                    'SECONDARY', 'BEGINNER',     0.75),

    ('MANUAL_QA_ENGINEER', 'TESTING_FUNDAMENTALS',    'CORE', 'INTERMEDIATE', 1.50),
    ('MANUAL_QA_ENGINEER', 'TEST_DESIGN_TECHNIQUES',  'CORE', 'INTERMEDIATE', 1.50),
    ('MANUAL_QA_ENGINEER', 'BOUNDARY_VALUE_ANALYSIS', 'CORE', 'INTERMEDIATE', 1.25),
    ('MANUAL_QA_ENGINEER', 'EQUIVALENCE_PARTITIONING','CORE', 'INTERMEDIATE', 1.25),
    ('MANUAL_QA_ENGINEER', 'EXPLORATORY_TESTING','SECONDARY','BEGINNER',     1.00),

    ('AUTOMATION_TEST_ENGINEER', 'SELENIUM',           'CORE', 'INTERMEDIATE', 1.50),
    ('AUTOMATION_TEST_ENGINEER', 'JAVA_SELENIUM',      'CORE', 'INTERMEDIATE', 1.25),
    ('AUTOMATION_TEST_ENGINEER', 'PAGE_OBJECT_MODEL',  'CORE', 'INTERMEDIATE', 1.25),
    ('AUTOMATION_TEST_ENGINEER', 'TESTNG',        'SECONDARY', 'BEGINNER',     1.00),
    ('AUTOMATION_TEST_ENGINEER', 'CI_INTEGRATED_TESTING','SECONDARY','BEGINNER',1.00),

    ('SDET', 'JAVA',                   'CORE',      'INTERMEDIATE', 1.25),
    ('SDET', 'SELENIUM',               'CORE',      'INTERMEDIATE', 1.25),
    ('SDET', 'FRAMEWORK_ARCHITECTURE', 'CORE',      'ADVANCED',     1.50),
    ('SDET', 'API_AUTOMATION',         'CORE',      'INTERMEDIATE', 1.25),
    ('SDET', 'FLAKY_TEST_DIAGNOSIS',   'SECONDARY', 'INTERMEDIATE', 1.00),

    ('API_TEST_ENGINEER', 'REST_ASSURED',  'CORE',      'INTERMEDIATE', 1.50),
    ('API_TEST_ENGINEER', 'POSTMAN',       'CORE',      'INTERMEDIATE', 1.00),
    ('API_TEST_ENGINEER', 'API_AUTOMATION','CORE',      'INTERMEDIATE', 1.50),
    ('API_TEST_ENGINEER', 'CONTRACT_TESTING','SECONDARY','BEGINNER',    0.75),

    ('PERFORMANCE_TEST_ENGINEER', 'JMETER',  'CORE',      'INTERMEDIATE', 1.50),
    ('PERFORMANCE_TEST_ENGINEER', 'K6',      'SECONDARY', 'BEGINNER',     1.00),
    ('PERFORMANCE_TEST_ENGINEER', 'PERFORMANCE_SCALABILITY','CORE','INTERMEDIATE', 1.25),

    ('DATABASE_DEVELOPER', 'SQL',               'CORE',      'ADVANCED',     1.50),
    ('DATABASE_DEVELOPER', 'STORED_PROCEDURES', 'CORE',      'INTERMEDIATE', 1.25),
    ('DATABASE_DEVELOPER', 'DATABASE_DESIGN',   'CORE',      'INTERMEDIATE', 1.25),
    ('DATABASE_DEVELOPER', 'INDEXING',          'SECONDARY', 'INTERMEDIATE', 1.00),

    ('DBA', 'DATABASE_ADMINISTRATION', 'CORE',      'ADVANCED',     1.50),
    ('DBA', 'BACKUP_RESTORE',          'CORE',      'INTERMEDIATE', 1.25),
    ('DBA', 'DB_REPLICATION',          'CORE',      'INTERMEDIATE', 1.25),
    ('DBA', 'PERFORMANCE_TUNING',      'CORE',      'INTERMEDIATE', 1.25),
    ('DBA', 'HIGH_AVAILABILITY',       'SECONDARY', 'BEGINNER',     1.00),
    ('DBA', 'DATABASE_SECURITY',       'SECONDARY', 'BEGINNER',     1.00),

    ('SQL_DEVELOPER', 'SQL',                'CORE',      'ADVANCED',     1.50),
    ('SQL_DEVELOPER', 'JOINS',              'CORE',      'INTERMEDIATE', 1.25),
    ('SQL_DEVELOPER', 'QUERY_OPTIMIZATION', 'CORE',      'INTERMEDIATE', 1.25),
    ('SQL_DEVELOPER', 'NORMALIZATION',      'SECONDARY', 'BEGINNER',     1.00),

    ('DATA_ENGINEER', 'ETL_ELT',          'CORE',      'INTERMEDIATE', 1.50),
    ('DATA_ENGINEER', 'DATA_PIPELINES',   'CORE',      'INTERMEDIATE', 1.50),
    ('DATA_ENGINEER', 'DATA_MODELING',    'CORE',      'INTERMEDIATE', 1.25),
    ('DATA_ENGINEER', 'SQL',              'CORE',      'INTERMEDIATE', 1.25),
    ('DATA_ENGINEER', 'PYTHON',           'SECONDARY', 'BEGINNER',     1.00),

    ('BUSINESS_ANALYST', 'REQUIREMENTS_GATHERING','CORE',      'INTERMEDIATE', 1.50),
    ('BUSINESS_ANALYST', 'USER_STORIES',          'CORE',      'INTERMEDIATE', 1.25),
    ('BUSINESS_ANALYST', 'ACCEPTANCE_CRITERIA',   'CORE',      'INTERMEDIATE', 1.25),
    ('BUSINESS_ANALYST', 'STAKEHOLDER_MANAGEMENT','CORE',      'INTERMEDIATE', 1.25),
    ('BUSINESS_ANALYST', 'AGILE_SCRUM',           'SECONDARY', 'BEGINNER',     1.00),
    ('BUSINESS_ANALYST', 'UML',                   'SECONDARY', 'BEGINNER',     0.75),
    ('BUSINESS_ANALYST', 'SQL_REPORTING',         'SECONDARY', 'BEGINNER',     0.75),

    ('TECHNICAL_BUSINESS_ANALYST', 'REQUIREMENTS_GATHERING','CORE','INTERMEDIATE',1.25),
    ('TECHNICAL_BUSINESS_ANALYST', 'SQL',                   'CORE','INTERMEDIATE',1.25),
    ('TECHNICAL_BUSINESS_ANALYST', 'REST_API',         'SECONDARY','BEGINNER',    1.00),
    ('TECHNICAL_BUSINESS_ANALYST', 'BPMN',             'SECONDARY','BEGINNER',    1.00),

    ('DEVOPS_ENGINEER', 'DOCKER',          'CORE',      'INTERMEDIATE', 1.50),
    ('DEVOPS_ENGINEER', 'KUBERNETES',      'CORE',      'INTERMEDIATE', 1.50),
    ('DEVOPS_ENGINEER', 'CICD_PIPELINES',  'CORE',      'INTERMEDIATE', 1.50),
    ('DEVOPS_ENGINEER', 'JENKINS',         'SECONDARY', 'BEGINNER',     1.00),
    ('DEVOPS_ENGINEER', 'GITHUB_ACTIONS',  'SECONDARY', 'BEGINNER',     1.00),
    ('DEVOPS_ENGINEER', 'LINUX',           'CORE',      'INTERMEDIATE', 1.25),
    ('DEVOPS_ENGINEER', 'TERRAFORM',       'SECONDARY', 'BEGINNER',     1.00),
    ('DEVOPS_ENGINEER', 'OBSERVABILITY',   'SECONDARY', 'BEGINNER',     1.00),

    ('SRE', 'OBSERVABILITY',      'CORE',      'INTERMEDIATE', 1.50),
    ('SRE', 'INCIDENT_RESPONSE',  'CORE',      'INTERMEDIATE', 1.50),
    ('SRE', 'KUBERNETES',         'CORE',      'INTERMEDIATE', 1.25),
    ('SRE', 'RELIABILITY_SCALABILITY','CORE',  'INTERMEDIATE', 1.25),
    ('SRE', 'LINUX',              'SECONDARY', 'INTERMEDIATE', 1.00),

    ('CLOUD_ENGINEER', 'AWS',       'CORE',      'INTERMEDIATE', 1.50),
    ('CLOUD_ENGINEER', 'IAC',       'CORE',      'INTERMEDIATE', 1.25),
    ('CLOUD_ENGINEER', 'NETWORKING','SECONDARY', 'BEGINNER',     1.00),

    ('CICD_ENGINEER', 'CICD_PIPELINES','CORE',      'ADVANCED',     1.50),
    ('CICD_ENGINEER', 'JENKINS',       'CORE',      'INTERMEDIATE', 1.25),
    ('CICD_ENGINEER', 'GITHUB_ACTIONS','CORE',      'INTERMEDIATE', 1.25),
    ('CICD_ENGINEER', 'MAVEN',         'SECONDARY', 'BEGINNER',     0.75),

    ('TECHNICAL_SUPPORT_ENGINEER', 'TROUBLESHOOTING_METHODOLOGY','CORE','INTERMEDIATE',1.50),
    ('TECHNICAL_SUPPORT_ENGINEER', 'LOG_ERROR_ANALYSIS',   'CORE',     'INTERMEDIATE',1.25),
    ('TECHNICAL_SUPPORT_ENGINEER', 'NETWORKING_FUNDAMENTALS','CORE',   'BEGINNER',    1.00),
    ('TECHNICAL_SUPPORT_ENGINEER', 'ITIL',                 'SECONDARY','BEGINNER',    1.00),
    ('TECHNICAL_SUPPORT_ENGINEER', 'CUSTOMER_COMMUNICATION','CORE',    'INTERMEDIATE',1.25),

    ('APPLICATION_SUPPORT_ENGINEER', 'APPLICATION_TROUBLESHOOTING','CORE','INTERMEDIATE',1.50),
    ('APPLICATION_SUPPORT_ENGINEER', 'SQL_TROUBLESHOOTING','CORE',     'INTERMEDIATE',1.25),
    ('APPLICATION_SUPPORT_ENGINEER', 'ROOT_CAUSE_ANALYSIS','CORE',     'INTERMEDIATE',1.25),

    ('PRODUCTION_SUPPORT_ENGINEER', 'ITSM_PROCESSES','CORE',      'INTERMEDIATE', 1.25),
    ('PRODUCTION_SUPPORT_ENGINEER', 'SLA_ESCALATION','CORE',      'INTERMEDIATE', 1.25),
    ('PRODUCTION_SUPPORT_ENGINEER', 'LOG_ERROR_ANALYSIS','CORE',  'INTERMEDIATE', 1.25),

    ('NETWORK_SUPPORT_ENGINEER', 'TCP_IP',            'CORE',      'INTERMEDIATE', 1.50),
    ('NETWORK_SUPPORT_ENGINEER', 'ROUTING_SWITCHING', 'CORE',      'INTERMEDIATE', 1.25),
    ('NETWORK_SUPPORT_ENGINEER', 'DNS',               'CORE',      'BEGINNER',     1.00),
    ('NETWORK_SUPPORT_ENGINEER', 'NETWORK_TROUBLESHOOTING','CORE', 'INTERMEDIATE', 1.25),

    ('TELECOM_ENGINEER', 'SIP',               'CORE',      'INTERMEDIATE', 1.50),
    ('TELECOM_ENGINEER', 'VOIP',              'CORE',      'INTERMEDIATE', 1.25),
    ('TELECOM_ENGINEER', 'LTE_5G',            'CORE',      'INTERMEDIATE', 1.25),
    ('TELECOM_ENGINEER', 'TELECOM_PROTOCOLS', 'CORE',      'INTERMEDIATE', 1.25),
    ('TELECOM_ENGINEER', 'PACKET_CAPTURE',    'SECONDARY', 'BEGINNER',     1.00),

    ('TECHNICAL_LEAD', 'SYSTEM_DESIGN',    'CORE',      'ADVANCED',     1.50),
    ('TECHNICAL_LEAD', 'CODE_REVIEW',      'CORE',      'INTERMEDIATE', 1.25),
    ('TECHNICAL_LEAD', 'MENTORING',        'CORE',      'INTERMEDIATE', 1.25),
    ('TECHNICAL_LEAD', 'ESTIMATION_PLANNING','SECONDARY','INTERMEDIATE', 1.00),

    ('ENGINEERING_MANAGER', 'STAKEHOLDER_COMMUNICATION','CORE', 'ADVANCED',     1.50),
    ('ENGINEERING_MANAGER', 'DELIVERY_GOVERNANCE',      'CORE', 'INTERMEDIATE', 1.25),
    ('ENGINEERING_MANAGER', 'CONFLICT_RESOLUTION',      'CORE', 'INTERMEDIATE', 1.25),
    ('ENGINEERING_MANAGER', 'RISK_MANAGEMENT',     'SECONDARY', 'INTERMEDIATE', 1.00),

    ('PRINCIPAL_ENGINEER', 'SYSTEM_DESIGN',          'CORE',      'EXPERT',   1.50),
    ('PRINCIPAL_ENGINEER', 'ARCHITECTURE_TRADEOFFS', 'CORE',      'EXPERT',   1.50),
    ('PRINCIPAL_ENGINEER', 'RELIABILITY_SCALABILITY','CORE',      'ADVANCED', 1.25),
    ('PRINCIPAL_ENGINEER', 'TECHNICAL_DEBT',         'SECONDARY', 'ADVANCED', 1.00),

    ('QA_LEAD', 'TESTING_FUNDAMENTALS', 'CORE',      'ADVANCED',     1.25),
    ('QA_LEAD', 'FRAMEWORK_ARCHITECTURE','CORE',     'INTERMEDIATE', 1.25),
    ('QA_LEAD', 'MENTORING',            'CORE',      'INTERMEDIATE', 1.25),
    ('QA_LEAD', 'ESTIMATION_PLANNING',  'SECONDARY', 'INTERMEDIATE', 1.00),

    ('DELIVERY_MANAGER', 'DELIVERY_GOVERNANCE',      'CORE',      'ADVANCED',     1.50),
    ('DELIVERY_MANAGER', 'RISK_MANAGEMENT',          'CORE',      'INTERMEDIATE', 1.25),
    ('DELIVERY_MANAGER', 'BUDGET_RESOURCE_PLANNING', 'CORE',      'INTERMEDIATE', 1.25),
    ('DELIVERY_MANAGER', 'STAKEHOLDER_COMMUNICATION','CORE',      'ADVANCED',     1.25),

    -- Support tiers. The CORE set widens and deepens with the tier rather
    -- than changing subject: an L3 is asked the L1 questions at a harder
    -- level plus the diagnosis and root-cause work an L1 never does.
    ('L1_SUPPORT_ENGINEER', 'TICKET_MANAGEMENT',        'CORE',      'BEGINNER',     1.50),
    ('L1_SUPPORT_ENGINEER', 'CUSTOMER_COMMUNICATION',   'CORE',      'INTERMEDIATE', 1.50),
    ('L1_SUPPORT_ENGINEER', 'TROUBLESHOOTING_METHODOLOGY','CORE',    'BEGINNER',     1.25),
    ('L1_SUPPORT_ENGINEER', 'ITSM_PROCESSES',           'CORE',      'BEGINNER',     1.00),
    ('L1_SUPPORT_ENGINEER', 'SLA_ESCALATION',           'SECONDARY', 'BEGINNER',     1.00),
    ('L1_SUPPORT_ENGINEER', 'KB_DOCUMENTATION',         'SECONDARY', 'BEGINNER',     0.75),

    ('L2_SUPPORT_ENGINEER', 'INCIDENT_DIAGNOSIS',       'CORE',      'INTERMEDIATE', 1.50),
    ('L2_SUPPORT_ENGINEER', 'LOG_ERROR_ANALYSIS',       'CORE',      'INTERMEDIATE', 1.50),
    ('L2_SUPPORT_ENGINEER', 'SQL_TROUBLESHOOTING',      'CORE',      'INTERMEDIATE', 1.25),
    ('L2_SUPPORT_ENGINEER', 'APPLICATION_TROUBLESHOOTING','CORE',    'INTERMEDIATE', 1.25),
    ('L2_SUPPORT_ENGINEER', 'CUSTOMER_COMMUNICATION',   'SECONDARY', 'INTERMEDIATE', 1.00),
    ('L2_SUPPORT_ENGINEER', 'NETWORK_TROUBLESHOOTING',  'SECONDARY', 'BEGINNER',     1.00),

    ('L3_SUPPORT_ENGINEER', 'ROOT_CAUSE_ANALYSIS',      'CORE',      'ADVANCED',     1.50),
    ('L3_SUPPORT_ENGINEER', 'APPLICATION_TROUBLESHOOTING','CORE',    'ADVANCED',     1.50),
    ('L3_SUPPORT_ENGINEER', 'LOG_AGGREGATION',          'CORE',      'INTERMEDIATE', 1.25),
    ('L3_SUPPORT_ENGINEER', 'SQL_TROUBLESHOOTING',      'CORE',      'ADVANCED',     1.25),
    ('L3_SUPPORT_ENGINEER', 'INCIDENT_RESPONSE',        'SECONDARY', 'INTERMEDIATE', 1.00),
    ('L3_SUPPORT_ENGINEER', 'PERFORMANCE_TUNING',       'SECONDARY', 'INTERMEDIATE', 1.00),

    ('TECHNICAL_OPERATIONS_ENGINEER', 'INCIDENT_RESPONSE',   'CORE',      'INTERMEDIATE', 1.50),
    ('TECHNICAL_OPERATIONS_ENGINEER', 'OBSERVABILITY',       'CORE',      'INTERMEDIATE', 1.25),
    ('TECHNICAL_OPERATIONS_ENGINEER', 'LINUX',               'CORE',      'INTERMEDIATE', 1.25),
    ('TECHNICAL_OPERATIONS_ENGINEER', 'SERVICE_AVAILABILITY','CORE',      'INTERMEDIATE', 1.25),
    ('TECHNICAL_OPERATIONS_ENGINEER', 'LOG_AGGREGATION',     'SECONDARY', 'BEGINNER',     1.00),
    ('TECHNICAL_OPERATIONS_ENGINEER', 'BASH',                'SECONDARY', 'BEGINNER',     1.00),

    -- Data-side QA. ETL testing is a SQL discipline before it is a tooling
    -- discipline, so SQL carries the heaviest weight of the CORE set.
    ('ETL_TESTING_ENGINEER', 'SQL',                 'CORE',      'ADVANCED',     1.50),
    ('ETL_TESTING_ENGINEER', 'ETL_ELT',             'CORE',      'INTERMEDIATE', 1.50),
    ('ETL_TESTING_ENGINEER', 'DATA_QUALITY',        'CORE',      'INTERMEDIATE', 1.25),
    ('ETL_TESTING_ENGINEER', 'DATA_WAREHOUSING',    'CORE',      'INTERMEDIATE', 1.25),
    ('ETL_TESTING_ENGINEER', 'TESTING_FUNDAMENTALS','SECONDARY', 'INTERMEDIATE', 1.00),
    ('ETL_TESTING_ENGINEER', 'DATA_MODELING',       'SECONDARY', 'BEGINNER',     1.00),

    ('DATA_QUALITY_ENGINEER', 'DATA_QUALITY',    'CORE',      'ADVANCED',     1.50),
    ('DATA_QUALITY_ENGINEER', 'SQL',             'CORE',      'ADVANCED',     1.50),
    ('DATA_QUALITY_ENGINEER', 'DATA_PIPELINES',  'CORE',      'INTERMEDIATE', 1.25),
    ('DATA_QUALITY_ENGINEER', 'DATA_MODELING',   'CORE',      'INTERMEDIATE', 1.00),
    ('DATA_QUALITY_ENGINEER', 'PYTHON',          'SECONDARY', 'INTERMEDIATE', 1.00),
    ('DATA_QUALITY_ENGINEER', 'ETL_ELT',         'SECONDARY', 'INTERMEDIATE', 1.00),

    -- Analyst roles. The product analyst is measured on the decision, the
    -- systems analyst on the specification, so the CORE sets diverge even
    -- though both sit in the business-analysis family.
    ('PRODUCT_ANALYST', 'REQUIREMENTS_GATHERING', 'CORE',      'INTERMEDIATE', 1.50),
    ('PRODUCT_ANALYST', 'USER_STORIES',           'CORE',      'INTERMEDIATE', 1.50),
    ('PRODUCT_ANALYST', 'ACCEPTANCE_CRITERIA',    'CORE',      'INTERMEDIATE', 1.25),
    ('PRODUCT_ANALYST', 'STAKEHOLDER_MANAGEMENT', 'CORE',      'INTERMEDIATE', 1.25),
    ('PRODUCT_ANALYST', 'SQL_REPORTING',          'SECONDARY', 'BEGINNER',     1.00),
    ('PRODUCT_ANALYST', 'BACKLOG_REFINEMENT',     'SECONDARY', 'INTERMEDIATE', 1.00),

    ('SYSTEMS_ANALYST', 'BRD_FRD_SRS',            'CORE',      'INTERMEDIATE', 1.50),
    ('SYSTEMS_ANALYST', 'PROCESS_MAPPING',        'CORE',      'INTERMEDIATE', 1.25),
    ('SYSTEMS_ANALYST', 'USE_CASES',              'CORE',      'INTERMEDIATE', 1.25),
    ('SYSTEMS_ANALYST', 'GAP_ANALYSIS',           'CORE',      'INTERMEDIATE', 1.25),
    ('SYSTEMS_ANALYST', 'UML',                    'SECONDARY', 'BEGINNER',     1.00),
    ('SYSTEMS_ANALYST', 'TRACEABILITY_MATRICES',  'SECONDARY', 'BEGINNER',     1.00),

    -- Build, infrastructure and platform. Separated from the generalist
    -- DevOps role because each is hired for a different half of it.
    ('BUILD_RELEASE_ENGINEER', 'CICD_PIPELINES',       'CORE',      'ADVANCED',     1.50),
    ('BUILD_RELEASE_ENGINEER', 'JENKINS',              'CORE',      'INTERMEDIATE', 1.25),
    ('BUILD_RELEASE_ENGINEER', 'DEPLOYMENT_STRATEGIES','CORE',      'INTERMEDIATE', 1.25),
    ('BUILD_RELEASE_ENGINEER', 'GIT',                  'CORE',      'ADVANCED',     1.25),
    ('BUILD_RELEASE_ENGINEER', 'MAVEN',                'SECONDARY', 'INTERMEDIATE', 1.00),
    ('BUILD_RELEASE_ENGINEER', 'ROLLBACK_DR',          'SECONDARY', 'INTERMEDIATE', 1.00),

    ('INFRA_AUTOMATION_ENGINEER', 'IAC',          'CORE',      'INTERMEDIATE', 1.50),
    ('INFRA_AUTOMATION_ENGINEER', 'TERRAFORM',    'CORE',      'INTERMEDIATE', 1.50),
    ('INFRA_AUTOMATION_ENGINEER', 'LINUX',        'CORE',      'INTERMEDIATE', 1.25),
    ('INFRA_AUTOMATION_ENGINEER', 'ANSIBLE',      'CORE',      'INTERMEDIATE', 1.00),
    ('INFRA_AUTOMATION_ENGINEER', 'BASH',         'SECONDARY', 'INTERMEDIATE', 1.00),
    ('INFRA_AUTOMATION_ENGINEER', 'SECRETS_MANAGEMENT','SECONDARY','BEGINNER',  1.00),

    ('PLATFORM_ENGINEER', 'KUBERNETES',   'CORE',      'ADVANCED',     1.50),
    ('PLATFORM_ENGINEER', 'DOCKER',       'CORE',      'ADVANCED',     1.25),
    ('PLATFORM_ENGINEER', 'OBSERVABILITY','CORE',      'INTERMEDIATE', 1.25),
    ('PLATFORM_ENGINEER', 'IAC',          'CORE',      'INTERMEDIATE', 1.25),
    ('PLATFORM_ENGINEER', 'HELM',         'SECONDARY', 'INTERMEDIATE', 1.00),
    ('PLATFORM_ENGINEER', 'HIGH_AVAILABILITY','SECONDARY','INTERMEDIATE', 1.00),

    -- Mobile.
    ('MOBILE_DEVELOPER', 'KOTLIN',            'CORE',      'INTERMEDIATE', 1.50),
    ('MOBILE_DEVELOPER', 'SWIFT',             'CORE',      'INTERMEDIATE', 1.50),
    ('MOBILE_DEVELOPER', 'REST_API',          'CORE',      'INTERMEDIATE', 1.25),
    ('MOBILE_DEVELOPER', 'STATE_MANAGEMENT',  'CORE',      'INTERMEDIATE', 1.00),
    ('MOBILE_DEVELOPER', 'RESPONSIVE_DESIGN', 'SECONDARY', 'BEGINNER',     0.75),

    ('MOBILE_TEST_ENGINEER', 'APPIUM',              'CORE',      'INTERMEDIATE', 1.50),
    ('MOBILE_TEST_ENGINEER', 'QA_AUTOMATION',       'CORE',      'INTERMEDIATE', 1.25),
    ('MOBILE_TEST_ENGINEER', 'TESTING_FUNDAMENTALS','CORE',      'INTERMEDIATE', 1.25),
    ('MOBILE_TEST_ENGINEER', 'PAGE_OBJECT_MODEL',   'CORE',      'INTERMEDIATE', 1.00),
    ('MOBILE_TEST_ENGINEER', 'CROSS_BROWSER_TESTING','SECONDARY','BEGINNER',     0.75),
    ('MOBILE_TEST_ENGINEER', 'FLAKY_TEST_DIAGNOSIS','SECONDARY', 'INTERMEDIATE', 1.00),

    -- Application developer: the language-agnostic enterprise delivery role.
    -- Kept deliberately broad, because this title is used for Java, .NET and
    -- Python shops alike; the resume match narrows it in practice.
    ('APPLICATION_DEVELOPER', 'PROGRAMMING_LANGUAGES','CORE',     'INTERMEDIATE', 1.25),
    ('APPLICATION_DEVELOPER', 'SQL',                 'CORE',      'INTERMEDIATE', 1.25),
    ('APPLICATION_DEVELOPER', 'REST_API',            'CORE',      'INTERMEDIATE', 1.25),
    ('APPLICATION_DEVELOPER', 'DESIGN_PATTERNS',     'CORE',      'INTERMEDIATE', 1.00),
    ('APPLICATION_DEVELOPER', 'GIT',                 'SECONDARY', 'INTERMEDIATE', 1.00),
    ('APPLICATION_DEVELOPER', 'SDLC_STLC',           'SECONDARY', 'BEGINNER',     0.75),

    ('TEST_ARCHITECT', 'FRAMEWORK_ARCHITECTURE','CORE',      'EXPERT',       1.50),
    ('TEST_ARCHITECT', 'QA_AUTOMATION',         'CORE',      'ADVANCED',     1.50),
    ('TEST_ARCHITECT', 'CI_INTEGRATED_TESTING', 'CORE',      'ADVANCED',     1.25),
    ('TEST_ARCHITECT', 'TEST_DESIGN_TECHNIQUES','CORE',      'ADVANCED',     1.25),
    ('TEST_ARCHITECT', 'PARALLEL_EXECUTION',    'SECONDARY', 'INTERMEDIATE', 1.00),
    ('TEST_ARCHITECT', 'FLAKY_TEST_DIAGNOSIS',  'SECONDARY', 'ADVANCED',     1.00),

    ('TELECOM_TEST_ENGINEER', 'TELECOM_PROTOCOLS','CORE',      'INTERMEDIATE', 1.50),
    ('TELECOM_TEST_ENGINEER', 'SIP',              'CORE',      'INTERMEDIATE', 1.25),
    ('TELECOM_TEST_ENGINEER', 'PACKET_CAPTURE',   'CORE',      'INTERMEDIATE', 1.25),
    ('TELECOM_TEST_ENGINEER', 'TESTING_FUNDAMENTALS','CORE',   'INTERMEDIATE', 1.25),
    ('TELECOM_TEST_ENGINEER', 'VOIP',             'SECONDARY', 'BEGINNER',     1.00),
    ('TELECOM_TEST_ENGINEER', 'QA_AUTOMATION',    'SECONDARY', 'BEGINNER',     1.00),

    -- Senior leadership (spec 4 and 5). These are assessed on judgment and
    -- organisational outcomes, so the CORE set is deliberately non-technical;
    -- the spec is explicit that seniority must not be inferred from tenure.
    ('PRINCIPAL_CONSULTANT', 'ARCHITECTURE_LEADERSHIP','CORE',      'EXPERT',       1.50),
    ('PRINCIPAL_CONSULTANT', 'STAKEHOLDER_MANAGEMENT', 'CORE',      'ADVANCED',     1.25),
    ('PRINCIPAL_CONSULTANT', 'SYSTEM_DESIGN',          'CORE',      'EXPERT',       1.50),
    ('PRINCIPAL_CONSULTANT', 'ESTIMATION_PLANNING',    'SECONDARY', 'ADVANCED',     1.00),

    ('DELIVERY_HEAD', 'DELIVERY_GOVERNANCE',      'CORE',      'EXPERT',   1.50),
    ('DELIVERY_HEAD', 'BUDGET_RESOURCE_PLANNING', 'CORE',      'ADVANCED', 1.25),
    ('DELIVERY_HEAD', 'STAKEHOLDER_MANAGEMENT',   'CORE',      'EXPERT',   1.50),
    ('DELIVERY_HEAD', 'RISK_MANAGEMENT',          'CORE',      'ADVANCED', 1.25),

    ('DIRECTOR', 'BUSINESS_STRATEGY',        'CORE',      'ADVANCED', 1.50),
    ('DIRECTOR', 'STAKEHOLDER_MANAGEMENT',   'CORE',      'EXPERT',   1.50),
    ('DIRECTOR', 'DELIVERY_GOVERNANCE',      'CORE',      'ADVANCED', 1.25),
    ('DIRECTOR', 'BUDGET_RESOURCE_PLANNING', 'SECONDARY', 'ADVANCED', 1.00),

    ('GENERAL_MANAGER', 'BUSINESS_STRATEGY',        'CORE',      'EXPERT',   1.50),
    ('GENERAL_MANAGER', 'BUDGET_RESOURCE_PLANNING', 'CORE',      'EXPERT',   1.50),
    ('GENERAL_MANAGER', 'STAKEHOLDER_MANAGEMENT',   'CORE',      'EXPERT',   1.25),
    ('GENERAL_MANAGER', 'CONFLICT_RESOLUTION',      'SECONDARY', 'ADVANCED', 1.00),

    ('VICE_PRESIDENT', 'BUSINESS_STRATEGY',      'CORE',      'EXPERT',   1.50),
    ('VICE_PRESIDENT', 'STAKEHOLDER_MANAGEMENT', 'CORE',      'EXPERT',   1.50),
    ('VICE_PRESIDENT', 'ARCHITECTURE_LEADERSHIP','CORE',      'ADVANCED', 1.25),
    ('VICE_PRESIDENT', 'RISK_MANAGEMENT',        'SECONDARY', 'EXPERT',   1.00)
) AS v (role_code, skill_code, importance, min_proficiency, weight)
JOIN job_roles r ON r.code = v.role_code
JOIN skills s ON s.code = v.skill_code
ON CONFLICT (job_role_id, skill_id) DO NOTHING;

-- --------------------------------------------------------------------------
-- Experience bands (spec 5)
-- ---------------------------------------------------------------------------
-- Boundaries follow the rule documented in V2 and docs/database-design.md:
-- min_months is INCLUSIVE, max_months is EXCLUSIVE, so the spec's
-- "more than 3 to 6 years" reads as [36, 72) with no overlap at the seam and
-- no gap either. A NULL max_months is open-ended.
--
-- The spec's lowest band starts at 1 year. The sub-1-year range is left
-- deliberately unseeded: administrators may add a graduate/fresher track
-- below one year without disturbing these defaults, which is exactly what
-- the exclusive-upper-bound rule makes safe.
-- --------------------------------------------------------------------------
INSERT INTO experience_bands (code, name, seniority_label, description, min_months, max_months, display_order) VALUES
    ('EARLY_CAREER', '1 to 3 years', 'Fresher / Junior / Early Career',
     'Early-career engineers. Expect fundamentals, guided delivery and growing independence.',
     12, 36, 10),
    ('ASSOCIATE_CONSULTANT', 'More than 3 to 6 years', 'Associate Consultant',
     'Delivers features independently and contributes to design discussions.',
     36, 72, 20),
    ('CONSULTANT', 'More than 6 to 10 years', 'Consultant',
     'Owns components end to end, mentors others and influences technical direction.',
     72, 120, 30),
    ('PRINCIPAL_CONSULTANT', 'More than 10 to 15 years', 'Principal Consultant',
     'Sets technical direction across teams and is accountable for architectural outcomes.',
     120, 180, 40),
    ('SENIOR_LEADERSHIP', 'More than 15 years', 'Director, VP, Delivery Head or General Manager',
     'Senior leadership. Judged on organisational outcomes as much as technical depth. '
     || 'Do not infer this title from tenure alone - weigh the target position, scope of '
     || 'responsibility and leadership expectations.',
     180, NULL, 50)
ON CONFLICT (code) DO NOTHING;
