-- ===========================================================================
-- V901: DEVELOPMENT SAMPLE QUESTION BANK - NOT APPLIED IN PRODUCTION
-- ---------------------------------------------------------------------------
-- A demonstration bank, not a complete one. Spec 19 is explicit that sample
-- data must not be passed off as the 1,000-questions-per-skill target, and
-- the admin coverage report is deliberately left showing the real shortfall.
-- The point of this file is that every screen has something truthful in it on
-- first boot: the selection engine has approved questions to choose from, the
-- reviewer has answers to mark, and the coverage report has a real gap to
-- display.
--
-- ---------------------------------------------------------------------------
-- Reproducing the application's duplicate detection in SQL
-- ---------------------------------------------------------------------------
-- questions.content_hash and normalized_text are NOT NULL and backed by a
-- partial unique index on (primary_skill_id, content_hash). They are normally
-- written by QuestionContentHasher. If this file computed them differently,
-- the application would not recognise a seeded question as a duplicate of
-- itself, and an administrator could re-add the same question by hand.
--
-- The two helpers below mirror that class exactly and are dropped at the end
-- of the migration, so they leave no permanent surface area behind:
--
--   normalize  NFKD, drop non-spacing marks, keep letters and digits
--              lowercased, collapse every other run to a single space, trim.
--              For the ASCII text in this file that is exactly
--              btrim(regexp_replace(lower(t), '[^a-z0-9]+', ' ', 'g')).
--
--   hash       SHA-256 of skillId + NUL + normalized, lower-case hex.
--              The NUL separator is assembled in bytea because PostgreSQL
--              rejects chr(0) in a text value.
-- ===========================================================================

CREATE FUNCTION nrp_seed_normalize(txt TEXT) RETURNS TEXT
    LANGUAGE sql IMMUTABLE AS
$$ SELECT btrim(regexp_replace(lower(txt), '[^a-z0-9]+', ' ', 'g')) $$;

CREATE FUNCTION nrp_seed_hash(skill_id UUID, txt TEXT) RETURNS TEXT
    LANGUAGE sql IMMUTABLE AS
$$ SELECT encode(
       digest(
           convert_to(skill_id::text, 'UTF8')
           || '\x00'::bytea
           || convert_to(nrp_seed_normalize(txt), 'UTF8'),
           'sha256'),
       'hex') $$;

-- ---------------------------------------------------------------------------
-- Questions
-- ---------------------------------------------------------------------------
-- public_ref is a readable, stable NRP-* identifier rather than the Q-xxxxxxxx
-- form the application generates at runtime. Stable refs let the options below
-- and the coding challenges in V902 point at a question without knowing its
-- generated UUID, and make a seeded question obvious in the admin UI.
--
-- Experience windows: min_experience_months is inclusive and is what keeps an
-- EXPERT architecture question away from a two-year candidate. Leaving
-- max_experience_months NULL means "still fair game at any seniority", which
-- is right for fundamentals and wrong for anything scoped to a level.
--
-- Everything here is APPROVED and attributed to the demo administrator, so
-- the selection engine can use it immediately. Candidate-authored questions
-- arriving through the approval workflow are a separate path and are not
-- seeded: an empty review queue on first boot is honest.
INSERT INTO questions (
    public_ref, question_text, question_type, primary_skill_id, topic, difficulty,
    min_experience_months, max_experience_months, expected_answer, explanation,
    estimated_time_seconds, max_score, source, review_status,
    approved_by_user_id, approved_at, author_user_id, created_by_user_id,
    normalized_text, content_hash)
SELECT v.public_ref, v.question_text, v.question_type, s.id, v.topic, v.difficulty,
       v.min_exp, v.max_exp, v.expected_answer, v.explanation,
       v.seconds, v.max_score, 'Next Round Prep sample bank', 'APPROVED',
       a.id, now(), a.id, a.id,
       nrp_seed_normalize(v.question_text),
       nrp_seed_hash(s.id, v.question_text)
FROM (VALUES

-- === Java ==================================================================
('NRP-JAVA-001', 'What is the difference between == and equals() when comparing two String variables in Java?',
 'SHORT_ANSWER', 'JAVA', 'Core Java', 'EASY', 0, 60,
 '== compares references - whether both variables point at the same object. equals() compares character content. String literals are interned into a shared pool, so two identical literals often compare true with ==, which is exactly why the bug is so easy to miss: it works until one of the strings is built at runtime.',
 'Looking for the interning trap specifically. A candidate who only says "== is reference, equals is value" has the textbook answer; one who explains why == sometimes appears to work has used it.',
 120, 1.00),

('NRP-JAVA-002', 'Which Java collection guarantees that iteration order matches insertion order while still rejecting duplicate elements?',
 'MCQ_SINGLE', 'JAVA', 'Collections', 'EASY', 0, NULL,
 NULL, 'LinkedHashSet keeps a doubly-linked list across its entries, giving insertion-order iteration on top of hash-set semantics.',
 60, 1.00),

('NRP-JAVA-003', 'Explain what happens when you modify a collection while iterating over it with an enhanced for loop, and how you would remove elements safely.',
 'SHORT_ANSWER', 'JAVA', 'Collections', 'MEDIUM', 12, NULL,
 'The iterator notices modCount changed and throws ConcurrentModificationException on the next call to next(). It is fail-fast, not a guarantee. Safe removal: Iterator.remove(), Collection.removeIf(), collecting into a new list, or a concurrent collection if the mutation really is from another thread.',
 'removeIf is the answer worth hearing - it is the one that stays readable. Mentioning that the exception is best-effort rather than guaranteed is a sign of real familiarity.',
 180, 1.00),

('NRP-JAVA-004', 'What is the output of the following Java code? int i = 0; System.out.println(i++ + ++i);',
 'CODE_OUTPUT_PREDICTION', 'JAVA', 'Operators', 'MEDIUM', 0, 72,
 '2', 'i++ evaluates to 0 and leaves i at 1; ++i raises i to 2 and evaluates to 2. 0 + 2 = 2.',
 90, 1.00),

('NRP-JAVA-005', 'Why is String immutable in Java, and what are the consequences for heavy string concatenation in a loop?',
 'LONG_FORM', 'JAVA', 'Core Java', 'MEDIUM', 12, NULL,
 'Immutability allows safe sharing: the string pool, safe use as a HashMap key with a cached hashCode, thread safety without synchronisation, and security for values such as file paths that are validated then used. The consequence is that concatenation in a loop allocates a new object each pass - quadratic copying. StringBuilder keeps one mutable buffer.',
 'Strong answers connect immutability to the hashCode cache and to the fact that a mutable key would corrupt a HashMap. Weak answers stop at "StringBuilder is faster".',
 240, 1.00),

('NRP-JAVA-006', 'In Java, which statement about the finally block is correct?',
 'MCQ_SINGLE', 'JAVA', 'Exceptions', 'MEDIUM', 0, NULL,
 NULL, 'finally runs on both the normal and exceptional paths. It is skipped only if the JVM exits or the thread dies.',
 90, 1.00),

('NRP-JAVA-007', 'Describe the contract between equals() and hashCode(). What breaks if you override only equals()?',
 'SHORT_ANSWER', 'JAVA', 'Core Java', 'MEDIUM', 12, NULL,
 'Equal objects must return equal hash codes; unequal objects may collide. Override equals() alone and two equal objects land in different buckets, so a HashMap lookup with an equal-but-distinct key misses, and a HashSet accepts a duplicate. The object is effectively lost in any hash-based collection.',
 'The telling detail is "you can put it in a HashMap and never get it back" - that is the symptom people actually hit.',
 180, 1.00),

('NRP-JAVA-008', 'What problem do Java streams solve that a traditional for loop does not, and when would you deliberately not use one?',
 'LONG_FORM', 'JAVA', 'Streams', 'MEDIUM', 24, NULL,
 'Streams express what to compute rather than how to iterate, compose cleanly, and can parallelise without restructuring. Reasons not to: debugging a long pipeline is harder, primitive boxing costs in hot paths, checked exceptions do not fit lambdas, and short-circuiting imperative logic with multiple exits is usually clearer as a loop.',
 'A candidate who cannot name a case against streams has usually adopted them as style rather than as a tool.',
 240, 1.00),

('NRP-JAVA-009', 'Which of the following are true about Java records? Select all that apply.',
 'MCQ_MULTI', 'JAVA', 'Modern Java', 'MEDIUM', 24, NULL,
 NULL, 'Records are implicitly final, generate equals/hashCode/toString from the components, and allow a compact constructor for validation. They may implement interfaces but cannot extend a class.',
 120, 2.00),

('NRP-JAVA-010', 'A service holds a HashMap shared across request threads and is occasionally returning stale values and, rarely, spinning at 100% CPU. Diagnose it.',
 'ROOT_CAUSE_ANALYSIS', 'JAVA', 'Concurrency', 'HARD', 36, NULL,
 'HashMap is not thread-safe. Without a happens-before edge, one thread may never observe another''s write - the stale reads. Concurrent resize can corrupt the bucket chain; on older JDKs that produced a cycle and an infinite loop in get(), which is the pegged CPU. Fix: ConcurrentHashMap, or confine and publish immutably.',
 'The pegged CPU is the giveaway. A candidate who has debugged this recognises it immediately; one who has only read about thread safety will mention the stale reads and stop.',
 300, 2.00),

-- === Python ================================================================
('NRP-PY-001', 'What is the difference between a list and a tuple in Python, beyond mutability?',
 'SHORT_ANSWER', 'PYTHON', 'Data Structures', 'EASY', 0, 60,
 'Tuples are hashable when their contents are, so they can be dict keys and set members; lists cannot. Tuples are marginally smaller and faster to construct. Convention also differs: a tuple is usually a fixed-shape record, a list a homogeneous sequence.',
 'The hashability point is the one with practical consequences. "Tuples are immutable" alone is a dictionary definition.',
 120, 1.00),

('NRP-PY-002', 'What is printed? def f(x, acc=[]): acc.append(x); return acc  --  print(f(1)); print(f(2))',
 'CODE_OUTPUT_PREDICTION', 'PYTHON', 'Functions', 'MEDIUM', 0, NULL,
 '[1] then [1, 2]', 'The default argument is evaluated once at definition time, so every call without an explicit acc shares the same list. The fix is a None sentinel.',
 120, 1.00),

('NRP-PY-003', 'Explain the Global Interpreter Lock and what it means for CPU-bound versus I/O-bound Python workloads.',
 'LONG_FORM', 'PYTHON', 'Concurrency', 'MEDIUM', 24, NULL,
 'The GIL lets only one thread execute Python bytecode at a time, so threads give no speedup on CPU-bound work - use multiprocessing, or drop into C/NumPy which releases it. I/O-bound work is unaffected in practice: the GIL is released around blocking calls, so threads or asyncio scale fine.',
 'Watch for the overcorrection "Python cannot do concurrency". The accurate statement is about parallel bytecode execution specifically.',
 240, 1.00),

('NRP-PY-004', 'Which Python construct guarantees a file is closed even if an exception is raised while reading it?',
 'MCQ_SINGLE', 'PYTHON', 'Core Python', 'EASY', 0, NULL,
 NULL, 'The with statement invokes the context manager protocol; __exit__ runs on both the normal and exceptional paths.',
 60, 1.00),

('NRP-PY-005', 'What is a Python decorator? Write one that logs how long the wrapped function took.',
 'SHORT_ANSWER', 'PYTHON', 'Functions', 'MEDIUM', 12, NULL,
 'A callable that takes a function and returns a replacement, applied with @. A timing decorator records perf_counter before and after, calls the wrapped function inside a try/finally so the timing survives an exception, and uses functools.wraps to preserve __name__ and __doc__.',
 'functools.wraps and the try/finally separate someone who has written decorators from someone who has read about them.',
 240, 1.00),

('NRP-PY-006', 'What is the difference between a shallow copy and a deep copy in Python, and when does it bite?',
 'SHORT_ANSWER', 'PYTHON', 'Core Python', 'MEDIUM', 12, NULL,
 'A shallow copy duplicates the outer container but shares the nested objects. Mutating a nested list through the copy changes the original. copy.deepcopy recurses. It bites with nested dicts from config or JSON, where a "copy" is edited and the source changes underneath.',
 NULL, 180, 1.00),

-- === JavaScript and TypeScript ============================================
('NRP-JS-001', 'Explain the difference between var, let and const in JavaScript.',
 'SHORT_ANSWER', 'JAVASCRIPT', 'Core JavaScript', 'EASY', 0, 60,
 'var is function-scoped and hoisted initialised to undefined. let and const are block-scoped and sit in the temporal dead zone until declared, so using them early throws rather than silently reading undefined. const prevents reassignment of the binding, not mutation of the object it points at.',
 '"const means the object cannot change" is the common wrong answer and worth probing.',
 120, 1.00),

('NRP-JS-002', 'What is the output? console.log(typeof null, typeof undefined, null == undefined, null === undefined);',
 'CODE_OUTPUT_PREDICTION', 'JAVASCRIPT', 'Types', 'MEDIUM', 0, NULL,
 'object undefined true false',
 'typeof null is a long-standing bug kept for compatibility. == treats null and undefined as equal to each other and to nothing else; === does not.',
 90, 1.00),

('NRP-JS-003', 'Explain the JavaScript event loop, and why a long synchronous function blocks rendering in a browser.',
 'LONG_FORM', 'JAVASCRIPT', 'Event Loop', 'MEDIUM', 24, NULL,
 'One thread runs the call stack. Completed async work queues callbacks; the loop runs a task only when the stack is empty, draining all microtasks (promises) before the next macrotask (timers, I/O). Rendering is work the same thread must do, so a long synchronous function starves it - the page freezes. Break the work up, or move it to a worker.',
 'The microtask-before-macrotask ordering is where this question separates people.',
 240, 1.00),

('NRP-JS-004', 'Which statements about Promise.all are correct? Select all that apply.',
 'MCQ_MULTI', 'JAVASCRIPT', 'Async', 'MEDIUM', 12, NULL,
 NULL, 'Promise.all rejects as soon as any input rejects, but does not cancel the others - they run to completion with their results discarded. Promise.allSettled is the variant that always waits for every input.',
 120, 2.00),

('NRP-TS-001', 'What is the difference between an interface and a type alias in TypeScript, and when does the choice matter?',
 'SHORT_ANSWER', 'TYPESCRIPT', 'Type System', 'MEDIUM', 12, NULL,
 'Interfaces are open - declaration merging lets a later declaration add members, which is how ambient library types are extended. Type aliases are closed but can express unions, intersections, tuples, mapped and conditional types. For an object shape they are near-interchangeable; for a union only the alias works; for augmenting a third-party type only the interface works.',
 NULL, 180, 1.00),

('NRP-TS-002', 'What does the "unknown" type give you that "any" does not?',
 'MCQ_SINGLE', 'TYPESCRIPT', 'Type System', 'MEDIUM', 12, NULL,
 NULL, 'unknown accepts any value but permits no operation until narrowed, so it pushes a check to the boundary. any disables checking entirely and the unsoundness spreads through everything it touches.',
 90, 1.00),

-- === React =================================================================
('NRP-REACT-001', 'What is the purpose of the key prop when rendering a list in React, and what goes wrong if you use the array index?',
 'SHORT_ANSWER', 'REACT', 'Rendering', 'MEDIUM', 12, NULL,
 'Keys let the reconciler match elements between renders. With an index, inserting or reordering shifts every key, so React reuses the wrong component instance: internal state and uncontrolled input values stay attached to the old position. Symptoms are a checkbox ticked on the wrong row or text in the wrong input.',
 'The specific symptom - state attached to the wrong row - is what proves the candidate has hit it rather than read it.',
 180, 1.00),

('NRP-REACT-002', 'A useEffect with an empty dependency array fetches data, but the component re-fetches on every render in development. Explain.',
 'ROOT_CAUSE_ANALYSIS', 'REACT', 'Hooks', 'MEDIUM', 24, NULL,
 'React 18 StrictMode deliberately mounts, unmounts and remounts each component in development to surface effects that are not cleanup-safe. The double fetch is the intended warning, not a bug in the effect. The real fix is an abort on cleanup so the discarded request cannot resolve into unmounted state.',
 'A candidate who says "remove StrictMode" has missed the point of the warning.',
 240, 1.00),

('NRP-REACT-003', 'When is useMemo actually worth adding?',
 'MCQ_SINGLE', 'REACT', 'Performance', 'MEDIUM', 24, NULL,
 NULL, 'Memoisation has its own cost. It pays when the computation is genuinely expensive, or when the value is a dependency of another hook or a memoised child where a new reference each render defeats the memoisation downstream.',
 120, 1.00),

-- === SQL and databases =====================================================
('NRP-SQL-001', 'What is the difference between an INNER JOIN and a LEFT JOIN?',
 'SHORT_ANSWER', 'SQL', 'Joins', 'EASY', 0, 60,
 'INNER JOIN keeps only rows matching on both sides. LEFT JOIN keeps every row from the left table, filling the right-hand columns with NULL where there is no match. LEFT JOIN is how you find absence - the unmatched rows are the ones with NULLs.',
 NULL, 120, 1.00),

('NRP-SQL-002', 'A LEFT JOIN with a WHERE clause on the right-hand table returns fewer rows than expected. Why?',
 'ROOT_CAUSE_ANALYSIS', 'SQL', 'Joins', 'MEDIUM', 12, NULL,
 'WHERE is applied after the join, and the unmatched rows have NULL in the right-hand columns. Any predicate on them evaluates to NULL, not TRUE, so those rows are filtered out and the LEFT JOIN silently behaves as an INNER JOIN. Move the predicate into the ON clause, or allow for NULL explicitly.',
 'This is the single most common SQL bug in reporting queries. Worth asking at every level.',
 240, 1.00),

('NRP-SQL-003', 'What is the difference between WHERE and HAVING?',
 'MCQ_SINGLE', 'SQL', 'Aggregation', 'EASY', 0, NULL,
 NULL, 'WHERE filters rows before grouping, so it cannot reference an aggregate. HAVING filters the groups afterwards and can. Filtering in WHERE when you can is also cheaper - fewer rows reach the aggregation.',
 90, 1.00),

('NRP-SQL-004', 'Explain why an index on a column does not help a query that wraps that column in a function, and what to do about it.',
 'SHORT_ANSWER', 'SQL', 'Indexing', 'HARD', 36, NULL,
 'A B-tree is ordered by the stored value. WHERE lower(email) = ? asks about a derived value the index knows nothing about, so the planner falls back to a scan. Options: an expression index on lower(email), store a normalised column, or rewrite the predicate to be sargable.',
 'Expression indexes are the answer that shows real PostgreSQL experience.',
 240, 2.00),

('NRP-SQL-005', 'Which isolation level permits a non-repeatable read but prevents a dirty read?',
 'MCQ_SINGLE', 'ISOLATION_LEVELS', 'Transactions', 'HARD', 36, NULL,
 NULL, 'READ COMMITTED sees only committed data, but a row re-read later in the same transaction may have changed. REPEATABLE READ prevents that.',
 120, 1.00),

('NRP-PG-001', 'What does EXPLAIN ANALYZE give you that EXPLAIN alone does not, and what is the cost of running it?',
 'SHORT_ANSWER', 'POSTGRESQL', 'Query Tuning', 'MEDIUM', 24, NULL,
 'EXPLAIN shows the plan and the planner''s estimates. EXPLAIN ANALYZE actually executes the statement and reports real row counts and timings, so you can see where the estimate was wrong - usually the cause of a bad plan. The cost is that it runs: wrap a write in a transaction you roll back.',
 'The "it actually runs the query" caveat matters. People have truncated tables with EXPLAIN ANALYZE DELETE.',
 180, 1.00),

('NRP-PG-002', 'Your PostgreSQL table has grown and a previously fast query is now slow, though the data volume has barely changed. What do you check?',
 'ROOT_CAUSE_ANALYSIS', 'POSTGRESQL', 'Operations', 'HARD', 36, NULL,
 'Table bloat from churn - dead tuples left by updates and deletes that autovacuum has not reclaimed, so the scan reads mostly dead rows. Check pg_stat_user_tables for n_dead_tup and last_autovacuum, confirm no long-running transaction is holding the vacuum horizon back, and re-check the plan in case stale statistics flipped it.',
 'The long-running transaction blocking vacuum is the detail that distinguishes an operator from a reader.',
 300, 2.00),

-- === Testing and automation ===============================================
('NRP-TEST-001', 'What is the difference between verification and validation in software testing?',
 'SHORT_ANSWER', 'TESTING_FUNDAMENTALS', 'Fundamentals', 'EASY', 0, 72,
 'Verification asks whether we built it right - does it meet the specification. Validation asks whether we built the right thing - does it meet the actual need. A product can pass verification completely and still fail validation because the specification was wrong.',
 NULL, 120, 1.00),

('NRP-TEST-002', 'Given an input field accepting ages from 18 to 65 inclusive, list the boundary values you would test.',
 'TEST_CASE_DESIGN', 'BOUNDARY_VALUE_ANALYSIS', 'Test Design', 'MEDIUM', 0, NULL,
 '17, 18, 19 and 64, 65, 66 - just below, on, and just above each boundary. Plus the non-numeric cases the specification implies but does not state: empty, zero, negative, a decimal, and a value beyond the field length.',
 'Strong answers note that the invalid-input cases are where the requirement is usually silent, and ask rather than assume.',
 240, 1.00),

('NRP-TEST-003', 'Which of these are appropriate uses of a mock in a unit test? Select all that apply.',
 'MCQ_MULTI', 'TESTING_FUNDAMENTALS', 'Unit Testing', 'MEDIUM', 12, NULL,
 NULL, 'Mock at the boundary - slow, non-deterministic or external collaborators. Mocking the type under test, or asserting on interactions with simple value objects, produces tests that fail on every refactor without catching a defect.',
 150, 2.00),

('NRP-SEL-001', 'What is the difference between an implicit wait and an explicit wait in Selenium, and why should they not be mixed?',
 'SHORT_ANSWER', 'SELENIUM', 'Waits', 'MEDIUM', 12, NULL,
 'An implicit wait is a global polling timeout on element lookup. An explicit wait blocks for a stated condition on a stated element. Mixed, the waits compound unpredictably - the implicit wait applies inside each poll of the explicit one, so a ten-second explicit wait can take far longer. Pick explicit waits and set the implicit wait to zero.',
 'The compounding behaviour is the practical reason, and it is the one that costs teams hours of flaky-test debugging.',
 180, 1.00),

('NRP-SEL-002', 'A Selenium test passes locally and fails in CI roughly one run in five. How do you approach it?',
 'ROOT_CAUSE_ANALYSIS', 'FLAKY_TEST_DIAGNOSIS', 'Flakiness', 'HARD', 36, NULL,
 'Treat intermittency as a timing or isolation defect, not an environment quirk. Establish whether it is order-dependent by running the class alone and shuffled; check for shared state between tests; replace any sleep with a wait on a condition; capture a screenshot, the DOM and the browser log at failure. CI is usually slower and narrower, which exposes a race the local machine hid.',
 'Reaching for a retry first is the wrong instinct and worth noting. Retries belong after the cause is understood.',
 300, 2.00),

('NRP-PW-001', 'What does Playwright''s auto-waiting do, and what does it not cover?',
 'SHORT_ANSWER', 'PLAYWRIGHT', 'Waits', 'MEDIUM', 12, NULL,
 'Before acting, Playwright waits for the element to be attached, visible, stable, enabled and able to receive events. It does not know about your application''s own readiness - a spinner that has gone but data that has not arrived, or a toast that must appear. Those need an explicit expectation on a visible condition.',
 NULL, 180, 1.00),

('NRP-POM-001', 'What problem does the Page Object Model solve, and how does it get misapplied?',
 'LONG_FORM', 'PAGE_OBJECT_MODEL', 'Framework Design', 'MEDIUM', 24, NULL,
 'It puts locators and page interactions in one place so a UI change is a single edit rather than a sweep through every test. Misapplied, page objects grow assertions and test logic, become a parallel application with inheritance trees, or get split per-URL rather than per-meaningful-component. A page object should expose intent - login(user) - not expose its locators.',
 NULL, 240, 1.00),

('NRP-API-001', 'Which HTTP status code should a REST API return when a request is well-formed but fails a business rule?',
 'MCQ_SINGLE', 'REST_API', 'HTTP', 'MEDIUM', 12, NULL,
 NULL, '422 Unprocessable Entity. 400 says the request itself was malformed; the distinction matters to a client deciding whether retrying the same payload could ever succeed.',
 90, 1.00),

('NRP-API-002', 'Explain idempotency in the context of HTTP methods, and why it matters for a payment API.',
 'LONG_FORM', 'REST_API', 'API Design', 'HARD', 36, NULL,
 'An idempotent request has the same effect applied once or many times. GET, PUT and DELETE are idempotent by specification; POST is not. For payments that is the whole problem: a client that times out cannot tell whether the charge happened, and a blind retry double-charges. The fix is a client-supplied idempotency key the server records against the result, returning the original response on a repeat.',
 'The idempotency key is the answer. Without it the candidate has the definition but not the engineering.',
 300, 2.00),

('NRP-APIAUTO-001', 'What should an API automation suite assert beyond the HTTP status code?',
 'SHORT_ANSWER', 'API_AUTOMATION', 'API Testing', 'MEDIUM', 12, NULL,
 'Response schema and types, not just presence. Business-meaningful field values. Error-body shape on the failure paths. Headers that clients depend on - content type, caching, correlation id. And the side effect: that the resource really was created, which a 201 alone does not prove.',
 NULL, 180, 1.00),

-- === DevOps, CI/CD, containers ============================================
('NRP-DOCKER-001', 'What is the difference between a Docker image and a container?',
 'SHORT_ANSWER', 'DOCKER', 'Fundamentals', 'EASY', 0, 60,
 'An image is the immutable layered filesystem plus metadata - a template. A container is a running instance with a thin writable layer on top. Many containers can share one image; the writable layer dies with the container unless a volume is mounted.',
 NULL, 120, 1.00),

('NRP-DOCKER-002', 'Why does ordering the instructions in a Dockerfile change build time so much?',
 'SHORT_ANSWER', 'DOCKER', 'Build Optimisation', 'MEDIUM', 12, NULL,
 'Each instruction is a cached layer, and a change invalidates that layer and everything after it. Copying the whole source before installing dependencies means any source edit re-runs the install. Copying the manifest, installing, then copying the source keeps the dependency layer cached across ordinary code changes.',
 NULL, 180, 1.00),

('NRP-DOCKER-003', 'Which of the following reduce the attack surface of a production container image? Select all that apply.',
 'MCQ_MULTI', 'DOCKER', 'Security', 'HARD', 36, NULL,
 NULL, 'A non-root USER, a minimal or distroless base, and a multi-stage build that leaves compilers and build secrets behind in the discarded stage. Note that a secret in an intermediate layer is still in the image history unless that stage is dropped.',
 180, 2.00),

('NRP-K8S-001', 'What is the difference between a Kubernetes liveness probe and a readiness probe?',
 'SHORT_ANSWER', 'KUBERNETES', 'Workloads', 'MEDIUM', 24, NULL,
 'Liveness asks whether the container should be restarted; readiness asks whether it should receive traffic. Confusing them is costly: a liveness probe that checks a database dependency restarts a healthy pod during a database blip, turning a degradation into an outage. Dependencies belong in readiness.',
 'The failure mode - restart storm during a dependency blip - is the answer worth hearing.',
 180, 1.00),

('NRP-K8S-002', 'A deployment rolls out and pods enter CrashLoopBackOff. Walk through your diagnosis.',
 'INCIDENT_SIMULATION', 'KUBERNETES', 'Operations', 'HARD', 36, NULL,
 'kubectl describe pod for events and the last termination reason and exit code; kubectl logs --previous for the crashed instance rather than the restarting one. Exit 137 points at an OOM kill and a memory limit; a config or secret that is missing or malformed shows as a startup failure; a liveness probe that is too aggressive restarts a container that was merely slow to warm up. Then check whether the image tag actually changed.',
 'Asking for --previous unprompted is the tell that someone has done this under pressure.',
 300, 2.00),

('NRP-CICD-001', 'What belongs in a CI pipeline versus a CD pipeline?',
 'SHORT_ANSWER', 'CICD_PIPELINES', 'Pipeline Design', 'MEDIUM', 24, NULL,
 'CI validates a change and produces one artifact: compile, unit and integration tests, static analysis, vulnerability scan, build. CD takes that same artifact through environments with deployment, smoke tests, and a gate before production. The rule that matters is build once, promote the same artifact - rebuilding per environment means production runs something no environment tested.',
 NULL, 180, 1.00),

('NRP-JENKINS-001', 'What is the practical difference between a declarative and a scripted Jenkins pipeline?',
 'MCQ_SINGLE', 'JENKINS', 'Pipelines', 'MEDIUM', 24, NULL,
 NULL, 'Declarative imposes a fixed structure that Jenkins can validate and visualise, and supports post conditions directly. Scripted is full Groovy - more flexible, less checkable. Declarative with a script block where needed covers nearly everything.',
 120, 1.00),

('NRP-GIT-001', 'Explain the difference between git merge and git rebase, and when each is inappropriate.',
 'LONG_FORM', 'GIT', 'Branching', 'MEDIUM', 12, NULL,
 'Merge records that two histories joined, preserving what actually happened at the cost of a noisier graph. Rebase replays commits onto a new base for a linear history, but writes new commits. Never rebase a branch others have pulled - their history diverges and the next merge duplicates every commit. Merge is wrong when a long-lived branch would bury the real change in merge commits.',
 'The "never rebase shared history" rule, stated with the reason, is the point of the question.',
 240, 1.00),

('NRP-GIT-002', 'You committed a file containing a live API key and pushed it. What do you do?',
 'SITUATIONAL', 'GIT', 'Operations', 'HARD', 24, NULL,
 'Rotate the key first. It is public from the moment it was pushed, and history rewriting does not un-publish it - forks, clones, CI caches and mirrors may hold it. Then purge it from history with filter-repo or BFG, force-push with the team coordinated, and add a pre-commit secret scan so the next one is caught before it leaves the machine.',
 'Rotation first is the whole answer. A candidate who starts with filter-branch is solving the visible problem rather than the real one.',
 240, 2.00),

('NRP-GHA-001', 'Why should a GitHub Actions workflow pin third-party actions to a commit SHA rather than a tag?',
 'MCQ_SINGLE', 'GITHUB_ACTIONS', 'Supply Chain', 'HARD', 36, NULL,
 NULL, 'A tag is mutable. Whoever controls the action repository can repoint v3 at new code, which then runs with your workflow''s secrets. A SHA is immutable, so the code you reviewed is the code that runs.',
 120, 1.00),

-- === Business analysis ====================================================
('NRP-BA-001', 'What is the difference between a functional and a non-functional requirement? Give an example of each.',
 'SHORT_ANSWER', 'REQUIREMENTS_GATHERING', 'Requirements', 'EASY', 0, 72,
 'A functional requirement says what the system does - "a user can reset their password by email". A non-functional requirement constrains how well - "the reset email is delivered within 60 seconds for 99% of requests". Non-functionals are where projects fail late, because they are the ones left unstated and untested.',
 NULL, 150, 1.00),

('NRP-BA-002', 'A stakeholder asks for "a report that is fast". How do you turn that into something testable?',
 'SITUATIONAL', 'REQUIREMENTS_GATHERING', 'Elicitation', 'MEDIUM', 12, NULL,
 'Find the decision behind it: who runs it, how often, what they do with the result, and what currently makes it unusable. Convert to a measurable statement with a number, a percentile and a data volume - "P95 under 3 seconds at 2 million rows" - then confirm it against the real constraint. "Fast" usually means "fast enough that I do not switch tasks", and the number follows from that.',
 'Good answers ask what the person does while waiting. That is what sets the threshold.',
 240, 1.00),

('NRP-BA-003', 'What is the purpose of a requirements traceability matrix?',
 'MCQ_SINGLE', 'TRACEABILITY_MATRICES', 'Requirements', 'MEDIUM', 12, NULL,
 NULL, 'It links each requirement forward to design, code and tests, and back to its origin. Its real value is impact analysis and finding requirements with no test coverage before a release, not documentation for its own sake.',
 90, 1.00),

('NRP-BA-004', 'Write a user story with acceptance criteria for a password reset feature.',
 'LONG_FORM', 'USER_STORIES', 'Agile', 'MEDIUM', 12, NULL,
 'As a registered user who has forgotten my password, I want to reset it by email so that I can regain access without contacting support. Acceptance criteria should be Given/When/Then and must cover the negative paths: unknown address returns the same neutral message as a known one to avoid account enumeration; the link is single-use and expires; using it invalidates existing sessions; repeated requests are rate limited.',
 'The enumeration-safe response is the criterion that separates a candidate who has shipped auth from one who has not.',
 300, 2.00),

-- === Database administration ==============================================
('NRP-DBA-001', 'What is database normalization, and when would you deliberately denormalize?',
 'SHORT_ANSWER', 'NORMALIZATION', 'Design', 'MEDIUM', 12, NULL,
 'Normalisation removes redundancy so each fact is stored once, which removes the update anomalies that come with duplicated data. Denormalise when the read cost of joining dominates - reporting and analytics - and you can accept the write-side duplication, keeping it consistent deliberately rather than by accident.',
 NULL, 180, 1.00),

('NRP-DBA-002', 'Describe the difference between a full backup, a differential backup and a transaction log backup, and how they combine in a restore.',
 'LONG_FORM', 'BACKUP_RECOVERY', 'Operations', 'HARD', 36, NULL,
 'Full is a complete copy. Differential holds everything changed since the last full. Log backups hold the change stream and are what make point-in-time recovery possible. A restore is the last full, then the latest differential, then every log backup in sequence to the target time. The point worth making: a backup that has never been restored is a hypothesis, not a backup.',
 'The untested-backup point is the one that matters operationally.',
 300, 2.00),

('NRP-DBA-003', 'Which of these are legitimate reasons to add an index? Select all that apply.',
 'MCQ_MULTI', 'INDEXING', 'Performance', 'MEDIUM', 24, NULL,
 NULL, 'Indexes support selective predicates, join keys, and sort or grouping order; a covering index can avoid the table read entirely. They are not free: every index is maintained on write and takes space, and an index on a low-cardinality column is usually ignored.',
 150, 2.00),

-- === Technical support and telecom ========================================
('NRP-SUP-001', 'A customer reports that the application is "down" but your monitoring shows all services healthy. How do you proceed?',
 'INCIDENT_SIMULATION', 'INCIDENT_DIAGNOSIS', 'Support', 'MEDIUM', 12, NULL,
 'Establish what "down" means for them specifically - which URL, which action, what they see, when it started, whether anyone else is affected. Monitoring showing green usually means it is not measuring what the user does: DNS, a regional CDN edge, their network or proxy, a stale cached bundle, or an account-specific data problem. Reproduce from their path before touching the platform.',
 'Narrowing from "down" to a reproducible statement before acting is the whole skill here.',
 240, 1.00),

('NRP-SUP-002', 'What is the difference between an incident and a problem in ITIL terms?',
 'MCQ_SINGLE', 'ITSM_PROCESSES', 'ITIL', 'EASY', 0, NULL,
 NULL, 'An incident is an unplanned interruption; the goal is to restore service, and a workaround counts. A problem is the underlying cause; the goal is to remove it. Treating every incident as a problem stalls restoration, and never raising problems guarantees the incident recurs.',
 90, 1.00),

('NRP-SUP-003', 'You must tell a frustrated customer that their issue needs another two days. How do you word it?',
 'BEHAVIORAL', 'CUSTOMER_COMMUNICATION', 'Communication', 'MEDIUM', 0, NULL,
 'Lead with the current state and the date, not an apology paragraph. Say specifically what is being done and what the next update time is. Do not explain internal process as though it were a reason. Offer a workaround if one exists, and commit only to a date you believe - a second slipped deadline costs far more than the first honest one.',
 'Listen for a committed next-update time. That is what actually reduces the follow-up emails.',
 240, 1.00),

('NRP-NET-001', 'Walk through what happens when a user types a URL and the page does not load, from DNS to the application.',
 'ROOT_CAUSE_ANALYSIS', 'NETWORK_TROUBLESHOOTING', 'Networking', 'MEDIUM', 12, NULL,
 'Resolve the name - is it the right address, is it cached stale. Reach the host - TCP connect on 443, is a firewall or proxy in the way. TLS - certificate validity, name match, chain. Then HTTP - status, redirect loop, response body. Work the layers in order rather than guessing; each step has a command that proves or clears it.',
 'The value is in the ordered elimination, not in naming the layers.',
 240, 1.00),

('NRP-TEL-001', 'In SIP, what does a 486 Busy Here response indicate, and how does it differ from a 603 Decline?',
 'MCQ_SINGLE', 'SIP', 'Signalling', 'MEDIUM', 24, NULL,
 NULL, '486 is endpoint-specific - that device is busy, so a proxy may fork to another registered contact. 603 is a final answer for the user at every location and ends the attempt.',
 120, 1.00),

('NRP-TEL-002', 'Users report one-way audio on VoIP calls that connect successfully. What causes this and how do you confirm it?',
 'ROOT_CAUSE_ANALYSIS', 'VOIP', 'Troubleshooting', 'HARD', 36, NULL,
 'Signalling and media take different paths: SIP completed, so the problem is RTP. Typically NAT - the SDP advertises a private address, or the return RTP has no pinhole - or an ACL permitting signalling but not the media port range. Confirm with a capture at both ends: see whether RTP leaves one side and arrives at the other, and compare the SDP address against the actual source.',
 'Separating the signalling plane from the media plane is the diagnostic insight being tested.',
 300, 2.00),

-- === Behavioral and leadership ============================================
('NRP-BEH-001', 'Tell me about a time you disagreed with a technical decision made by your team. What did you do?',
 'BEHAVIORAL', 'CONFLICT_RESOLUTION', 'Teamwork', 'MEDIUM', 12, NULL,
 NULL, 'Mark against OWNERSHIP, COLLABORATION and CONFLICT_HANDLING. Look for a specific incident, a position argued on evidence, and - importantly - what they did once the decision went against them. Committing to a decision you argued against is the behaviour that matters.',
 300, 5.00),

('NRP-BEH-002', 'Describe a production incident you were involved in. What was your role and what changed afterwards?',
 'BEHAVIORAL', 'INCIDENT_RESPONSE', 'Operations', 'MEDIUM', 24, NULL,
 NULL, 'Mark against STAR_STRUCTURE, OWNERSHIP and INCIDENT_COMPOSURE. The follow-through is the signal: a candidate who can name the specific change made afterwards was present for the review, not just the outage.',
 300, 5.00),

('NRP-BEH-003', 'Tell me about something you got wrong that had real consequences.',
 'BEHAVIORAL', 'MENTORING', 'Growth', 'MEDIUM', 12, NULL,
 NULL, 'Mark against OWNERSHIP and LEARNING_AGILITY. A sanitised near-miss, or a disguised strength, is itself the answer. Look for the specific mistake named without hedging.',
 300, 5.00),

('NRP-LEAD-001', 'Your team must ship in two weeks. Testing has found a defect that affects a small number of users but has no workaround. How do you decide?',
 'LEADERSHIP_SCENARIO', 'DELIVERY_GOVERNANCE', 'Leadership', 'HARD', 72, NULL,
 NULL, 'Mark against LEADERSHIP_JUDGMENT and CUSTOMER_FOCUS. Look for: establishing who is affected and how badly before deciding, whether the decision is reversible, who actually owns the call, and how it is communicated. A candidate who simply picks ship or slip without framing the trade-off has answered a different question.',
 420, 5.00),

('NRP-LEAD-002', 'A senior engineer on your team is technically excellent but others avoid working with them. How do you handle it?',
 'LEADERSHIP_SCENARIO', 'CONFLICT_RESOLUTION', 'Leadership', 'HARD', 72, NULL,
 NULL, 'Mark against LEADERSHIP_JUDGMENT, COLLABORATION and COMMUNICATION_CLARITY. Look for gathering specific observable behaviour before the conversation, separating the behaviour from the person, and a willingness to say that technical output does not exempt someone. Avoidance dressed up as tolerance is the common weak answer.',
 420, 5.00),

-- === System design =========================================================
('NRP-SD-001', 'Design a URL shortener. Walk through your approach.',
 'SYSTEM_DESIGN', 'SYSTEM_DESIGN', 'Design', 'HARD', 36, NULL,
 'Expect: clarifying scale and read/write ratio first; key generation by counter-plus-encoding or hash with collision handling, and why random keys matter if enumeration is a concern; a key-value store rather than a relational one; aggressive caching given the read skew; redirect status choice, 301 versus 302, and its effect on analytics; and the operational questions - expiry, custom aliases, abuse.',
 'The strongest signal is asking about scale and read/write ratio before designing anything. Jumping to a schema is the common failure.',
 900, 5.00),

('NRP-SD-002', 'What is the practical difference between horizontal and vertical scaling, and what forces the choice?',
 'SHORT_ANSWER', 'SYSTEM_DESIGN', 'Design', 'MEDIUM', 24, NULL,
 'Vertical is a bigger machine - simple, no application change, bounded by the largest machine available and a single failure domain. Horizontal is more machines - effectively unbounded and redundant, but forces you to deal with state, coordination and consistency. The forcing factor is usually availability rather than throughput: one machine cannot be patched without downtime.',
 NULL, 180, 1.00),

('NRP-SD-003', 'Which statements about caching are correct? Select all that apply.',
 'MCQ_MULTI', 'CACHING', 'Design', 'HARD', 36, NULL,
 NULL, 'A cache trades consistency for latency. Invalidation, not storage, is the hard part. A cache that has never been load-tested cold is a hidden dependency - the thundering herd on restart can take down the origin it was protecting.',
 180, 2.00),

('NRP-DP-001', 'When would you use the Strategy pattern rather than a conditional?',
 'SHORT_ANSWER', 'DESIGN_PATTERNS', 'Design', 'MEDIUM', 24, NULL,
 'When the set of behaviours grows independently of the caller and each variant is substantial, or when variants must be selected at runtime or supplied by another module. A two-branch conditional that will stay two branches is clearer as a conditional - introducing a strategy there adds indirection and buys nothing.',
 'The valuable part is knowing when not to. Pattern enthusiasm without that is a liability in a codebase.',
 180, 1.00)

) AS v (public_ref, question_text, question_type, skill_code, topic, difficulty,
        min_exp, max_exp, expected_answer, explanation, seconds, max_score)
JOIN skills s ON s.code = v.skill_code
CROSS JOIN LATERAL (
    SELECT u.id FROM users u WHERE lower(u.email) = 'admin@nextroundprep.dev'
) AS a (id)
ON CONFLICT (public_ref) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Options for the multiple-choice questions
-- ---------------------------------------------------------------------------
-- Every distractor is a belief someone actually holds. An obviously wrong
-- option makes a four-option question a two-option question and inflates the
-- score. Explanations are attached to the distractors as well as the key,
-- because the review screen shows them and that is where the learning is.
INSERT INTO question_options (question_id, option_label, option_text, is_correct, explanation, display_order)
SELECT q.id, v.label, v.option_text, v.is_correct, v.explanation, v.display_order
FROM (VALUES
    ('NRP-JAVA-002', 'A', 'HashSet', FALSE, 'Hash order, which is neither insertion nor sorted order.', 1),
    ('NRP-JAVA-002', 'B', 'LinkedHashSet', TRUE, 'A linked list across the entries preserves insertion order.', 2),
    ('NRP-JAVA-002', 'C', 'TreeSet', FALSE, 'Sorted by natural order or a comparator, not by insertion.', 3),
    ('NRP-JAVA-002', 'D', 'ArrayList', FALSE, 'Keeps insertion order but permits duplicates.', 4),

    ('NRP-JAVA-006', 'A', 'It runs only when an exception was thrown', FALSE, 'It runs on both paths.', 1),
    ('NRP-JAVA-006', 'B', 'It runs whether or not an exception was thrown', TRUE, 'Including when the try block returns.', 2),
    ('NRP-JAVA-006', 'C', 'It runs only if there is no catch block', FALSE, 'The two are independent.', 3),
    ('NRP-JAVA-006', 'D', 'It cannot be used with try-with-resources', FALSE, 'It can; resources close before finally runs.', 4),

    ('NRP-JAVA-009', 'A', 'A record is implicitly final', TRUE, 'Records cannot be extended.', 1),
    ('NRP-JAVA-009', 'B', 'A record generates equals, hashCode and toString from its components', TRUE, 'Value semantics are the point of the construct.', 2),
    ('NRP-JAVA-009', 'C', 'A record can extend another class', FALSE, 'It already extends java.lang.Record. It may implement interfaces.', 3),
    ('NRP-JAVA-009', 'D', 'A compact constructor can validate or normalise the components', TRUE, 'The usual home for argument validation.', 4),

    ('NRP-PY-004', 'A', 'try / except', FALSE, 'Catches the error but does not close the file.', 1),
    ('NRP-PY-004', 'B', 'The with statement', TRUE, '__exit__ runs on both the normal and exceptional paths.', 2),
    ('NRP-PY-004', 'C', 'Calling close() at the end of the block', FALSE, 'Skipped entirely if an exception is raised first.', 3),
    ('NRP-PY-004', 'D', 'Relying on garbage collection', FALSE, 'Works on CPython by refcount, and is not guaranteed anywhere else.', 4),

    ('NRP-JS-004', 'A', 'It resolves with an array of results in the order the promises were passed', TRUE, 'Input order, not completion order.', 1),
    ('NRP-JS-004', 'B', 'It rejects as soon as any input promise rejects', TRUE, 'Fail-fast on the first rejection.', 2),
    ('NRP-JS-004', 'C', 'It cancels the remaining promises when one rejects', FALSE, 'Promises are not cancellable. The rest run and their results are discarded.', 3),
    ('NRP-JS-004', 'D', 'Promise.allSettled waits for every input regardless of outcome', TRUE, 'Which is why it is the right choice for independent work.', 4),

    ('NRP-TS-002', 'A', 'unknown allows any operation without a cast', FALSE, 'That is any. unknown allows none until narrowed.', 1),
    ('NRP-TS-002', 'B', 'unknown accepts any value but requires narrowing before use', TRUE, 'It forces the check to the boundary instead of letting unsoundness spread.', 2),
    ('NRP-TS-002', 'C', 'unknown is assignable to every other type', FALSE, 'That is any, and it is why any is dangerous.', 3),
    ('NRP-TS-002', 'D', 'unknown only applies to function parameters', FALSE, 'It is an ordinary type usable anywhere.', 4),

    ('NRP-REACT-003', 'A', 'On every value passed to a child component', FALSE, 'Memoisation has a cost; applied everywhere it is a net loss.', 1),
    ('NRP-REACT-003', 'B', 'When the computation is expensive, or the reference is a dependency of another hook or a memoised child', TRUE, 'The two cases where it actually pays.', 2),
    ('NRP-REACT-003', 'C', 'Whenever a component re-renders more than once', FALSE, 'Re-rendering is normal and usually cheap.', 3),
    ('NRP-REACT-003', 'D', 'To prevent a child from ever re-rendering', FALSE, 'useMemo memoises a value; it makes no such guarantee.', 4),

    ('NRP-SQL-003', 'A', 'WHERE filters groups, HAVING filters rows', FALSE, 'Reversed.', 1),
    ('NRP-SQL-003', 'B', 'WHERE filters rows before grouping, HAVING filters groups afterwards', TRUE, 'Which is why only HAVING can reference an aggregate.', 2),
    ('NRP-SQL-003', 'C', 'They are interchangeable', FALSE, 'Sometimes equivalent in result, never in cost or capability.', 3),
    ('NRP-SQL-003', 'D', 'HAVING can only be used with ORDER BY', FALSE, 'HAVING accompanies GROUP BY.', 4),

    ('NRP-SQL-005', 'A', 'READ UNCOMMITTED', FALSE, 'Permits dirty reads.', 1),
    ('NRP-SQL-005', 'B', 'READ COMMITTED', TRUE, 'No dirty reads, but a row re-read later may have changed.', 2),
    ('NRP-SQL-005', 'C', 'REPEATABLE READ', FALSE, 'Prevents the non-repeatable read.', 3),
    ('NRP-SQL-005', 'D', 'SERIALIZABLE', FALSE, 'Prevents it, and phantoms too.', 4),

    ('NRP-TEST-003', 'A', 'Replacing a third-party HTTP client so the test does not depend on a network', TRUE, 'A slow, non-deterministic boundary.', 1),
    ('NRP-TEST-003', 'B', 'Replacing the class under test with a mock', FALSE, 'Then the test asserts the mock behaves like the mock.', 2),
    ('NRP-TEST-003', 'C', 'Replacing a clock so a time-dependent branch is reachable', TRUE, 'The alternative is a sleep and a flaky test.', 3),
    ('NRP-TEST-003', 'D', 'Mocking a simple value object to assert which getters were called', FALSE, 'Couples the test to the implementation; it fails on every refactor and catches nothing.', 4),

    ('NRP-API-001', 'A', '400 Bad Request', FALSE, 'Says the request itself was malformed, which it was not.', 1),
    ('NRP-API-001', 'B', '422 Unprocessable Entity', TRUE, 'Well-formed, understood, but semantically rejected.', 2),
    ('NRP-API-001', 'C', '500 Internal Server Error', FALSE, 'Blames the server for the client''s business-rule violation.', 3),
    ('NRP-API-001', 'D', '409 Conflict', FALSE, 'Reserved for a conflict with current resource state, such as a concurrent edit.', 4),

    ('NRP-DOCKER-003', 'A', 'Running the process as a non-root USER', TRUE, 'Limits what a container escape is worth.', 1),
    ('NRP-DOCKER-003', 'B', 'Using a minimal or distroless base image', TRUE, 'No shell and no package manager is a great deal less to exploit.', 2),
    ('NRP-DOCKER-003', 'C', 'Running with --privileged so the container manages its own security', FALSE, 'Removes nearly all isolation. The opposite of hardening.', 3),
    ('NRP-DOCKER-003', 'D', 'Using a multi-stage build so compilers and build secrets stay out of the final image', TRUE, 'A secret in a discarded stage never reaches the shipped layers.', 4),

    ('NRP-JENKINS-001', 'A', 'Declarative is a restricted, validatable structure; scripted is full Groovy', TRUE, 'The trade is checkability against flexibility.', 1),
    ('NRP-JENKINS-001', 'B', 'Scripted pipelines cannot use shared libraries', FALSE, 'Both can.', 2),
    ('NRP-JENKINS-001', 'C', 'Declarative pipelines cannot run stages in parallel', FALSE, 'parallel is supported directly.', 3),
    ('NRP-JENKINS-001', 'D', 'Declarative is deprecated', FALSE, 'It is the recommended default.', 4),

    ('NRP-GHA-001', 'A', 'SHA-pinned actions run faster', FALSE, 'Resolution cost is negligible either way.', 1),
    ('NRP-GHA-001', 'B', 'A tag is mutable, so the action''s owner can change what runs with your secrets', TRUE, 'The supply-chain reason, and the only one that matters.', 2),
    ('NRP-GHA-001', 'C', 'Tags are not supported for third-party actions', FALSE, 'They are, which is the problem.', 3),
    ('NRP-GHA-001', 'D', 'SHA pinning is required to use a self-hosted runner', FALSE, 'Unrelated.', 4),

    ('NRP-BA-003', 'A', 'To satisfy an audit requirement', FALSE, 'A side effect, not the purpose.', 1),
    ('NRP-BA-003', 'B', 'To link requirements to design, code and tests for impact analysis and coverage gaps', TRUE, 'Its working value: what breaks if this changes, and what is untested.', 2),
    ('NRP-BA-003', 'C', 'To track developer productivity', FALSE, 'Not what it measures.', 3),
    ('NRP-BA-003', 'D', 'To replace the test plan', FALSE, 'It references the tests; it does not describe them.', 4),

    ('NRP-DBA-003', 'A', 'The column is used in a selective WHERE predicate', TRUE, 'The core case.', 1),
    ('NRP-DBA-003', 'B', 'The column is a join key', TRUE, 'Avoids a scan on the inner side.', 2),
    ('NRP-DBA-003', 'C', 'The column is boolean with an even split', FALSE, 'Too low-cardinality to be selective; the planner will usually ignore it.', 3),
    ('NRP-DBA-003', 'D', 'The index covers the query, so the table itself need not be read', TRUE, 'An index-only scan.', 4),

    ('NRP-SUP-002', 'A', 'They are the same thing with different severities', FALSE, 'They are different processes with different goals.', 1),
    ('NRP-SUP-002', 'B', 'An incident is an interruption to be restored; a problem is the underlying cause to be removed', TRUE, 'Restoration can use a workaround; problem management cannot.', 2),
    ('NRP-SUP-002', 'C', 'A problem is an incident that breached its SLA', FALSE, 'A breach changes escalation, not classification.', 3),
    ('NRP-SUP-002', 'D', 'Incidents are raised by customers, problems by engineers', FALSE, 'Either can raise either.', 4),

    ('NRP-TEL-001', 'A', '486 and 603 are equivalent', FALSE, 'Their scope differs, and so does what a proxy does next.', 1),
    ('NRP-TEL-001', 'B', '486 means that endpoint is busy; 603 declines for the user at every location', TRUE, 'Which is why a proxy may fork after 486 but not after 603.', 2),
    ('NRP-TEL-001', 'C', '486 is a provisional response', FALSE, 'Provisional responses are 1xx.', 3),
    ('NRP-TEL-001', 'D', '603 indicates a server error', FALSE, '6xx is a global failure, not a server fault; 5xx is the server class.', 4),

    ('NRP-SD-003', 'A', 'A cache trades consistency for latency', TRUE, 'Stale reads are the price.', 1),
    ('NRP-SD-003', 'B', 'Invalidation is harder than storage', TRUE, 'Knowing when the value became wrong is the real problem.', 2),
    ('NRP-SD-003', 'C', 'A cache removes the need to make the origin fast', FALSE, 'The origin still serves every miss, and every request after a cold start.', 3),
    ('NRP-SD-003', 'D', 'A cold cache after restart can overwhelm the origin', TRUE, 'The thundering herd, and the reason to test cold.', 4)
) AS v (public_ref, label, option_text, is_correct, explanation, display_order)
JOIN questions q ON q.public_ref = v.public_ref
ON CONFLICT (question_id, option_label) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Rubric links for the behavioral and leadership questions
-- ---------------------------------------------------------------------------
-- Without these the reviewer screen offers a free-text box and nothing to
-- mark against, which is the situation the rubrics in V15 exist to prevent.
INSERT INTO question_behavioral_rubrics (question_id, rubric_id)
SELECT q.id, b.id
FROM (VALUES
    ('NRP-BEH-001',  'OWNERSHIP'),
    ('NRP-BEH-001',  'COLLABORATION'),
    ('NRP-BEH-001',  'CONFLICT_HANDLING'),
    ('NRP-BEH-002',  'STAR_STRUCTURE'),
    ('NRP-BEH-002',  'OWNERSHIP'),
    ('NRP-BEH-002',  'INCIDENT_COMPOSURE'),
    ('NRP-BEH-003',  'OWNERSHIP'),
    ('NRP-BEH-003',  'LEARNING_AGILITY'),
    ('NRP-LEAD-001', 'LEADERSHIP_JUDGMENT'),
    ('NRP-LEAD-001', 'CUSTOMER_FOCUS'),
    ('NRP-LEAD-001', 'COMMUNICATION_CLARITY'),
    ('NRP-LEAD-002', 'LEADERSHIP_JUDGMENT'),
    ('NRP-LEAD-002', 'COLLABORATION'),
    ('NRP-LEAD-002', 'COMMUNICATION_CLARITY'),
    ('NRP-SUP-003',  'COMMUNICATION_CLARITY'),
    ('NRP-SUP-003',  'CUSTOMER_FOCUS'),
    ('NRP-GIT-002',  'INCIDENT_COMPOSURE'),
    ('NRP-GIT-002',  'OWNERSHIP'),
    ('NRP-GIT-002',  'PROBLEM_SOLVING'),
    ('NRP-BA-002',   'PROBLEM_SOLVING'),
    ('NRP-BA-002',   'CUSTOMER_FOCUS'),
    ('NRP-BA-002',   'COMMUNICATION_CLARITY')
) AS v (public_ref, rubric_code)
JOIN questions q ON q.public_ref = v.public_ref
JOIN behavioral_rubrics b ON b.code = v.rubric_code
ON CONFLICT (question_id, rubric_id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Tags
-- ---------------------------------------------------------------------------
INSERT INTO question_tags (question_id, tag)
SELECT q.id, 'sample-bank'
FROM questions q
WHERE q.public_ref LIKE 'NRP-%'
ON CONFLICT (question_id, tag) DO NOTHING;

-- The helpers were needed only to reproduce QuestionContentHasher for the
-- rows above. Leaving them behind would be a second, divergent definition of
-- the duplicate rule for someone to find later and trust.
DROP FUNCTION nrp_seed_hash(UUID, TEXT);
DROP FUNCTION nrp_seed_normalize(TEXT);
