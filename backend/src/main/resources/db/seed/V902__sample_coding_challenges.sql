-- ===========================================================================
-- V902: DEVELOPMENT SAMPLE CODING CHALLENGES - NOT APPLIED IN PRODUCTION
-- ---------------------------------------------------------------------------
-- Ten runnable challenges so the IDE, the runner integration and the
-- partial-credit scoring path all have real material on first boot. Without
-- these the coding screen is reachable but empty, which hides exactly the
-- integration that is most likely to be broken.
--
-- Every challenge is stdin/stdout driven. That is not a stylistic choice: the
-- isolated runner (spec 9) executes a whole program and compares captured
-- stdout, so a challenge that depends on a test harness calling a named
-- function could not be graded by it.
--
-- ---------------------------------------------------------------------------
-- Answer-key material
-- ---------------------------------------------------------------------------
-- coding_test_cases rows with visibility = 'HIDDEN' and everything in
-- reference_solutions are answer keys. V5 documents the rule and the
-- repositories filter on visibility at the SQL level. Each challenge below
-- deliberately keeps a hidden case that the visible ones do not imply - an
-- empty result, a single element, a boundary - so that passing the samples
-- is not the same as passing the challenge.
--
-- Starter code is a skeleton with the input parsing already written. The
-- candidate is being assessed on the approach, not on remembering how to
-- read a line in a language they picked from a dropdown.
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
-- The question rows
-- ---------------------------------------------------------------------------
-- A coding challenge is a question first. It is selected, weighted, timed and
-- scored through the same path as everything else; coding_challenges only
-- adds the execution detail.
INSERT INTO questions (
    public_ref, question_text, question_type, primary_skill_id, topic, difficulty,
    min_experience_months, max_experience_months, expected_answer, explanation,
    estimated_time_seconds, max_score, source, review_status,
    approved_by_user_id, approved_at, author_user_id, created_by_user_id,
    normalized_text, content_hash)
SELECT v.public_ref, v.question_text, v.question_type, s.id, v.topic, v.difficulty,
       v.min_exp, v.max_exp, NULL, v.explanation,
       v.seconds, v.max_score, 'Next Round Prep sample bank', 'APPROVED',
       a.id, now(), a.id, a.id,
       nrp_seed_normalize(v.question_text),
       nrp_seed_hash(s.id, v.question_text)
FROM (VALUES

('NRP-CODE-001', 'Print the second largest distinct value in a list of integers.',
 'CODING_CHALLENGE', 'JAVA', 'Arrays', 'EASY', 0, 60,
 'A single pass holding the best two distinct values is the intended solution. Sorting is accepted but is a weaker answer at this level. The case that separates candidates is a list with no second distinct value.',
 900, 5.00),

('NRP-CODE-002', 'Find the length of the longest substring with no repeated characters.',
 'CODING_CHALLENGE', 'PYTHON', 'Strings', 'MEDIUM', 12, NULL,
 'The sliding window with a last-seen index is linear. A candidate who restarts the window at the repeat rather than moving it past the previous occurrence gets the wrong answer on "abba", which is why that case is hidden.',
 1500, 8.00),

('NRP-CODE-003', 'Decide whether a string of brackets is correctly balanced and nested.',
 'CODING_CHALLENGE', 'JAVASCRIPT', 'Stacks', 'MEDIUM', 12, NULL,
 'A stack, with the two failure modes handled: a closer that does not match the top, and a non-empty stack at the end. Counting brackets without a stack passes "([)]" and is wrong.',
 1200, 6.00),

('NRP-CODE-004', 'Report the three most frequent words in a line of text, most frequent first.',
 'CODING_CHALLENGE', 'JAVA', 'Maps and Sorting', 'MEDIUM', 24, NULL,
 'Counting is the easy half. The tie-break is the half that is usually missed: equal counts must be ordered alphabetically, and fewer than three distinct words must print only what exists.',
 1500, 8.00),

('NRP-CODE-005', 'Write a query listing each customer''s completed order count and total value, busiest first.',
 'SQL_QUERY', 'SQL', 'Aggregation', 'MEDIUM', 12, NULL,
 'A LEFT JOIN with the status filter in the ON clause, not the WHERE clause. Putting it in WHERE turns the outer join back into an inner one and silently drops the customer who has never completed an order - who is exactly the row the report exists to show.',
 1200, 8.00),

('NRP-CODE-006', 'The binary search below returns the wrong answer for some inputs. Find and fix the defect.',
 'DEBUGGING', 'PYTHON', 'Debugging', 'MEDIUM', 12, NULL,
 'The loop condition excludes the final single-element window, so a value sitting at the point where low meets high is never compared. It is the classic off-by-one, and it is invisible until a test looks for the first or last element.',
 900, 6.00),

('NRP-CODE-007', 'Given a log stream, report the clock minute with the most ERROR lines.',
 'CODING_CHALLENGE', 'PYTHON', 'Log Analysis', 'MEDIUM', 24, NULL,
 'Realistic support work: parse, bucket, rank. The tie-break to the earliest minute matters because an incident timeline that reports a later minute points the investigation at the wrong place.',
 1500, 8.00),

('NRP-CODE-008', 'Compute the pagination metadata for a list endpoint and reject invalid page parameters.',
 'CODING_CHALLENGE', 'REST_API', 'Pagination', 'MEDIUM', 12, NULL,
 'Three things get missed: a total of zero is zero pages and not one, the last page has no next, and an out-of-range page size is a client error rather than something to silently clamp.',
 1200, 6.00),

('NRP-CODE-009', 'Implement the retry decision for a failed automated test.',
 'CODING_CHALLENGE', 'FLAKY_TEST_DIAGNOSIS', 'Test Reliability', 'MEDIUM', 24, NULL,
 'The judgement being tested is which failures may be retried at all. Retrying an assertion failure converts a real defect into a flaky test and is the single most damaging thing a retry policy can do.',
 1200, 6.00),

('NRP-CODE-010', 'Compute a cart total with per-line quantities, rounded to two decimal places.',
 'CODING_CHALLENGE', 'TYPESCRIPT', 'State and Totals', 'EASY', 0, 72,
 'Short on purpose. What is being watched is the rounding: accumulating floating point and rounding once at the end, rather than rounding each line and summing the error.',
 900, 5.00)

) AS v (public_ref, question_text, question_type, skill_code, topic, difficulty,
        min_exp, max_exp, explanation, seconds, max_score)
JOIN skills s ON s.code = v.skill_code
CROSS JOIN LATERAL (
    SELECT u.id FROM users u WHERE lower(u.email) = 'admin@nextroundprep.dev'
) AS a (id)
ON CONFLICT (public_ref) DO NOTHING;

-- ---------------------------------------------------------------------------
-- The challenges
-- ---------------------------------------------------------------------------
-- Time and memory limits are per execution and are enforced by the runner, not
-- by the application. They are set generously: a limit tight enough to fail a
-- correct-but-unoptimised solution turns a correctness question into a
-- performance question without saying so.
INSERT INTO coding_challenges (
    question_id, problem_statement, constraints_text, input_spec, output_spec,
    sample_io_json, time_limit_ms, memory_limit_mb, expected_approach,
    complexity_expectation, sql_schema_setup, challenge_kind)
SELECT q.id, v.problem_statement, v.constraints_text, v.input_spec, v.output_spec,
       v.sample_io_json, v.time_limit_ms, 256, v.expected_approach,
       v.complexity, v.sql_schema_setup, v.challenge_kind
FROM (VALUES

('NRP-CODE-001',
$ps$Read a list of integers and print the second largest **distinct** value.

If the list contains fewer than two distinct values, print `NONE`.

Note that "second largest distinct" is not the same as "the second element after sorting": in `4 7 7 2 9` the answer is `7`, not `4`.$ps$,
 '1 <= n <= 100000. Each value fits in a signed 32-bit integer. Values may repeat and may be negative.',
 'Line 1: n, the count. Line 2: n integers separated by single spaces.',
 'A single line: the second largest distinct value, or NONE.',
$io$[{"stdin":"5\n4 7 7 2 9","stdout":"7"},{"stdin":"3\n5 5 5","stdout":"NONE"}]$io$,
 5000,
 'One pass holding the largest and second largest distinct values seen. Accept a sort-and-scan as a correct but weaker answer. The failure to watch for is treating a repeat of the maximum as the second largest.',
 'O(n) time, O(1) extra space', NULL, 'ALGORITHM'),

('NRP-CODE-002',
$ps$Read a single line and print the length of the longest substring that contains no repeated character.

For `abcabcbb` the answer is `3` (`abc`). For `bbbbb` it is `1`.$ps$,
 'The line is 1 to 100000 characters of printable ASCII, which may include spaces.',
 'A single line of text.',
 'A single line: one integer, the length.',
$io$[{"stdin":"abcabcbb","stdout":"3"},{"stdin":"bbbbb","stdout":"1"}]$io$,
 5000,
 'Sliding window with a map of character to last-seen index. On a repeat, the window start moves to one past the previous occurrence - but never backwards, which is the subtlety "abba" exposes.',
 'O(n) time, O(k) space in the alphabet size', NULL, 'ALGORITHM'),

('NRP-CODE-003',
$ps$Read a single line containing only the characters `(`, `)`, `[`, `]`, `{` and `}`.

Print `VALID` if every bracket is closed by the matching type in the correct order, and `INVALID` otherwise.$ps$,
 '1 to 100000 characters. No other characters appear.',
 'A single line of brackets.',
 'A single line: VALID or INVALID.',
$io$[{"stdin":"([]{})","stdout":"VALID"},{"stdin":"([)]","stdout":"INVALID"}]$io$,
 5000,
 'A stack of expected closers. Both failure modes must be handled: a mismatch against the top, and a stack that is not empty when the input ends.',
 'O(n) time, O(n) space', NULL, 'ALGORITHM'),

('NRP-CODE-004',
$ps$Read a single line of lower-case words separated by single spaces and print the three most frequent words.

Print one word per line as `word count`, most frequent first. Where counts are equal, order alphabetically. If the line contains fewer than three distinct words, print only the words that exist.$ps$,
 '1 to 20000 words. Words are lower-case letters only.',
 'A single line of space-separated words.',
 'Up to three lines, each `word count`.',
$io$[{"stdin":"the cat the dog the bird cat","stdout":"the 3\ncat 2\nbird 1"},{"stdin":"a b","stdout":"a 1\nb 1"}]$io$,
 5000,
 'Count into a map, then sort by count descending and word ascending, then take three. The alphabetical tie-break and the fewer-than-three case are both commonly missed.',
 'O(n log n) time', NULL, 'ALGORITHM'),

('NRP-CODE-005',
$ps$Using the schema provided, write a single query that returns one row per customer with:

  * `name` - the customer name
  * `completed_orders` - how many of their orders have status `COMPLETED`
  * `total_value` - the sum of those orders' amounts, or `0.00` if there are none

Order by `completed_orders` descending, then `name` ascending. **Every customer must appear**, including those who have never completed an order.$ps$,
 'Return exactly the three columns named above, in that order. One statement only.',
 'No stdin. The schema below is created before your query runs.',
 'The query result set.',
$io$[{"stdin":"","stdout":"Acme Ltd|2|450.00"}]$io$,
 10000,
 'LEFT JOIN with the status predicate in the ON clause and COALESCE around the SUM. Moving the status test into WHERE silently converts the outer join to an inner join and drops the zero-order customer - the exact row the report is for.',
 'A single statement; no correlated subquery per row',
$sql$CREATE TABLE customers (
    id   INTEGER PRIMARY KEY,
    name TEXT NOT NULL
);

CREATE TABLE orders (
    id          INTEGER PRIMARY KEY,
    customer_id INTEGER NOT NULL REFERENCES customers (id),
    status      TEXT    NOT NULL,
    amount      NUMERIC(10, 2) NOT NULL
);

INSERT INTO customers (id, name) VALUES
    (1, 'Acme Ltd'),
    (2, 'Borealis'),
    (3, 'Cinder Works');

INSERT INTO orders (id, customer_id, status, amount) VALUES
    (1, 1, 'COMPLETED', 200.00),
    (2, 1, 'COMPLETED', 250.00),
    (3, 1, 'CANCELLED', 999.00),
    (4, 2, 'COMPLETED', 125.50),
    (5, 2, 'PENDING',   75.00);
$sql$, 'SQL'),

('NRP-CODE-006',
$ps$The binary search in the editor returns `-1` for values that are present in the array.

Find the defect, fix it, and leave the rest of the program alone. The program reads a sorted array and a target, and prints the index of the target or `-1` if it is absent.$ps$,
 'The array is sorted ascending and contains 1 to 100000 distinct integers.',
 'Line 1: the sorted integers, space separated. Line 2: the target.',
 'A single line: the index of the target, or -1.',
$io$[{"stdin":"1 3 5 7 9\n7","stdout":"3"},{"stdin":"1 3 5 7 9\n1","stdout":"0"}]$io$,
 5000,
 'The loop condition is `low < high`, so the final one-element window is never examined. It must be `low <= high`. A candidate who rewrites the whole function instead of locating the defect has not demonstrated the skill being tested.',
 'O(log n) time - a linear rewrite is not a fix', NULL, 'DEBUGGING'),

('NRP-CODE-007',
$ps$Read a log stream and print the clock minute that contains the most `ERROR` lines.

Each line looks like:

    2026-01-05T10:17:32Z ERROR payment gateway timeout

Print the minute and the count, separated by a space, using the minute format `YYYY-MM-DDTHH:MM`. Ignore every line whose level is not `ERROR`. If two minutes tie, print the earlier one. If there are no ERROR lines at all, print `NONE`.$ps$,
 '0 to 200000 lines. Lines are already in chronological order, but do not rely on it.',
 'Zero or more log lines on stdin.',
 'A single line: `minute count`, or NONE.',
$io$[{"stdin":"2026-01-05T10:17:32Z ERROR gateway timeout\n2026-01-05T10:17:48Z ERROR gateway timeout\n2026-01-05T10:18:01Z INFO recovered","stdout":"2026-01-05T10:17 2"}]$io$,
 5000,
 'Truncate the timestamp to the minute, count only ERROR lines, then take the maximum with the earliest minute winning a tie. The empty case must print NONE rather than failing on an empty maximum.',
 'O(n) time in the number of lines', NULL, 'LOG_ANALYSIS'),

('NRP-CODE-008',
$ps$A list endpoint accepts `page` (1-based), `size` and knows the `total` number of matching records. Compute its pagination metadata.

Print exactly:

    offset=<offset> pages=<totalPages> hasNext=<true|false>

Reject the request by printing `400` instead if `page` is less than 1, or `size` is less than 1 or greater than 100. A `total` of zero is zero pages, and the last page has no next page.$ps$,
 'All three values are integers. total may be 0. page may point past the end, which is not an error.',
 'A single line: `page size total`.',
 'A single line: the metadata line, or 400.',
$io$[{"stdin":"1 20 55","stdout":"offset=0 pages=3 hasNext=true"},{"stdin":"3 20 55","stdout":"offset=40 pages=3 hasNext=false"}]$io$,
 5000,
 'Validate first, then ceiling division for the page count, then offset = (page - 1) * size. hasNext is page < totalPages, which falls out correctly for both the empty and the past-the-end cases.',
 'O(1)', NULL, 'API_IMPLEMENTATION'),

('NRP-CODE-009',
$ps$An automated suite retries failures. Decide whether a given failure may be retried.

Print `RETRY` only when both hold:

  * the outcome is an infrastructure failure - `TIMEOUT` or `CONNECTION_RESET`
  * this is not the final attempt (`attempt` is less than `maxAttempts`)

Print `STOP` otherwise. In particular `ASSERTION_FAILED` is never retried: it is a result, not an interruption. `PASS` is never retried either.$ps$,
 'attempt and maxAttempts are integers with 1 <= attempt <= maxAttempts <= 10. The outcome is one of PASS, TIMEOUT, ASSERTION_FAILED, CONNECTION_RESET.',
 'A single line: `attempt maxAttempts outcome`.',
 'A single line: RETRY or STOP.',
$io$[{"stdin":"1 3 TIMEOUT","stdout":"RETRY"},{"stdin":"2 3 ASSERTION_FAILED","stdout":"STOP"}]$io$,
 5000,
 'Two conditions, and the one that carries the judgement is excluding ASSERTION_FAILED. Retrying a genuine assertion failure is how a real defect becomes a "flaky test" and stops being investigated.',
 'O(1)', NULL, 'TEST_AUTOMATION'),

('NRP-CODE-010',
$ps$Read a JSON array of cart lines on a single line and print the total, to exactly two decimal places.

Each line is an object with a `price` (a number) and a `qty` (a whole number). An empty array totals `0.00`.$ps$,
 '0 to 1000 lines. Prices are non-negative and have at most two decimal places. The total is below 1000000.',
 'A single line of JSON.',
 'A single line: the total with exactly two decimal places.',
$io$[{"stdin":"[{\"price\":19.99,\"qty\":2},{\"price\":9.99,\"qty\":1}]","stdout":"49.97"},{"stdin":"[]","stdout":"0.00"}]$io$,
 5000,
 'Accumulate, then round once at the end. Rounding each line before summing accumulates visible error, and the hidden third-of-a-penny case is there to catch it.',
 'O(n)', NULL, 'FRONTEND_COMPONENT')

) AS v (public_ref, problem_statement, constraints_text, input_spec, output_spec,
        sample_io_json, time_limit_ms, expected_approach, complexity,
        sql_schema_setup, challenge_kind)
JOIN questions q ON q.public_ref = v.public_ref
ON CONFLICT (question_id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Offered languages and starter code
-- ---------------------------------------------------------------------------
-- The frontend intersects this list with the runner's allowlist, so a language
-- enabled here that the runner refuses simply does not appear. Starter code
-- carries the input parsing because the candidate is being assessed on the
-- approach and not on recalling a language's stdin idiom under time pressure.
INSERT INTO coding_challenge_languages (coding_challenge_id, language, starter_code, display_order)
SELECT c.id, v.language, v.starter_code, v.display_order
FROM (VALUES

('NRP-CODE-001', 'JAVA', $sc$import java.util.*;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = Integer.parseInt(in.nextLine().trim());
        int[] values = new int[n];
        StringTokenizer tok = new StringTokenizer(in.nextLine());
        for (int i = 0; i < n; i++) {
            values[i] = Integer.parseInt(tok.nextToken());
        }

        // TODO: print the second largest distinct value, or NONE.
    }
}
$sc$, 1),

('NRP-CODE-001', 'PYTHON', $sc$import sys


def main() -> None:
    data = sys.stdin.read().split()
    n = int(data[0])
    values = [int(x) for x in data[1:1 + n]]

    # TODO: print the second largest distinct value, or NONE.


main()
$sc$, 2),

('NRP-CODE-002', 'PYTHON', $sc$import sys


def main() -> None:
    text = sys.stdin.readline().rstrip("\n")

    # TODO: print the length of the longest substring with no repeated character.


main()
$sc$, 1),

('NRP-CODE-002', 'JAVA', $sc$import java.io.*;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine();
        if (text == null) {
            text = "";
        }

        // TODO: print the length of the longest substring with no repeated character.
    }
}
$sc$, 2),

('NRP-CODE-003', 'JAVASCRIPT', $sc$const input = require('fs').readFileSync(0, 'utf8').split('\n')[0] ?? '';

// TODO: print VALID or INVALID.
$sc$, 1),

('NRP-CODE-003', 'PYTHON', $sc$import sys


def main() -> None:
    brackets = sys.stdin.readline().strip()

    # TODO: print VALID or INVALID.


main()
$sc$, 2),

('NRP-CODE-004', 'JAVA', $sc$import java.io.*;
import java.util.*;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String line = in.readLine();
        String[] words = (line == null || line.isBlank()) ? new String[0] : line.trim().split("\\s+");

        // TODO: print up to three lines of "word count", most frequent first,
        //       ties broken alphabetically.
    }
}
$sc$, 1),

('NRP-CODE-004', 'PYTHON', $sc$import sys


def main() -> None:
    words = sys.stdin.readline().split()

    # TODO: print up to three lines of "word count", most frequent first,
    #       ties broken alphabetically.


main()
$sc$, 2),

('NRP-CODE-005', 'SQL', $sc$-- The customers and orders tables already exist.
-- Return: name, completed_orders, total_value
-- Every customer must appear, including those with no completed orders.

SELECT
$sc$, 1),

('NRP-CODE-006', 'PYTHON', $sc$import sys


def binary_search(values: list[int], target: int) -> int:
    low, high = 0, len(values) - 1
    while low < high:
        mid = (low + high) // 2
        if values[mid] == target:
            return mid
        if values[mid] < target:
            low = mid + 1
        else:
            high = mid - 1
    return -1


def main() -> None:
    lines = sys.stdin.read().splitlines()
    values = [int(x) for x in lines[0].split()]
    target = int(lines[1])
    print(binary_search(values, target))


main()
$sc$, 1),

('NRP-CODE-007', 'PYTHON', $sc$import sys


def main() -> None:
    lines = [line for line in sys.stdin.read().splitlines() if line.strip()]

    # TODO: print "<YYYY-MM-DDTHH:MM> <count>" for the minute with the most
    #       ERROR lines, earliest minute winning a tie, or NONE.


main()
$sc$, 1),

('NRP-CODE-008', 'JAVA', $sc$import java.util.*;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int page = in.nextInt();
        int size = in.nextInt();
        int total = in.nextInt();

        // TODO: print the metadata line, or 400 if the parameters are invalid.
    }
}
$sc$, 1),

('NRP-CODE-008', 'PYTHON', $sc$import sys


def main() -> None:
    page, size, total = (int(x) for x in sys.stdin.read().split())

    # TODO: print the metadata line, or 400 if the parameters are invalid.


main()
$sc$, 2),

('NRP-CODE-009', 'PYTHON', $sc$import sys


def main() -> None:
    attempt_raw, max_raw, outcome = sys.stdin.read().split()
    attempt, max_attempts = int(attempt_raw), int(max_raw)

    # TODO: print RETRY or STOP.


main()
$sc$, 1),

('NRP-CODE-009', 'JAVA', $sc$import java.util.*;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int attempt = in.nextInt();
        int maxAttempts = in.nextInt();
        String outcome = in.next();

        // TODO: print RETRY or STOP.
    }
}
$sc$, 2),

('NRP-CODE-010', 'TYPESCRIPT', $sc$type CartLine = { price: number; qty: number };

const raw: string = require('fs').readFileSync(0, 'utf8').trim() || '[]';
const lines: CartLine[] = JSON.parse(raw);

// TODO: print the total with exactly two decimal places.
$sc$, 1),

('NRP-CODE-010', 'JAVASCRIPT', $sc$const raw = require('fs').readFileSync(0, 'utf8').trim() || '[]';
const lines = JSON.parse(raw);

// TODO: print the total with exactly two decimal places.
$sc$, 2)

) AS v (public_ref, language, starter_code, display_order)
JOIN questions q ON q.public_ref = v.public_ref
JOIN coding_challenges c ON c.question_id = q.id
ON CONFLICT (coding_challenge_id, language) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Test cases
-- ---------------------------------------------------------------------------
-- PUBLIC cases are shown in the IDE and may be run on demand. HIDDEN cases are
-- never serialised to the browser and are what the score is actually made of.
-- The split is deliberate: each challenge keeps at least one hidden edge case
-- that the public samples do not hint at, so a solution tuned to the visible
-- examples does not score full marks.
INSERT INTO coding_test_cases (
    coding_challenge_id, name, stdin, expected_output, visibility, weight,
    comparison_mode, display_order)
SELECT c.id, v.name, v.stdin, v.expected_output, v.visibility, v.weight,
       v.comparison_mode, v.display_order
FROM (VALUES

-- NRP-CODE-001
('NRP-CODE-001', 'sample - duplicated maximum', E'5\n4 7 7 2 9', '7', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-001', 'sample - all identical', E'3\n5 5 5', 'NONE', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-001', 'single element', E'1\n42', 'NONE', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-001', 'all negative', E'6\n-1 -2 -3 -4 -5 -6', '-2', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-001', 'repeated 32-bit maximum', E'4\n2147483647 2147483647 5 9', '9', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 5),

-- NRP-CODE-002
('NRP-CODE-002', 'sample - abcabcbb', 'abcabcbb', '3', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-002', 'sample - all same character', 'bbbbb', '1', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-002', 'window must not move backwards', 'abba', '2', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-002', 'repeat at the seam', 'pwwkew', '3', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-002', 'no repeats at all', 'abcdef', '6', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 5),
('NRP-CODE-002', 'spaces count as characters', 'a b a', '3', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 6),

-- NRP-CODE-003
('NRP-CODE-003', 'sample - nested and balanced', '([]{})', 'VALID', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-003', 'sample - interleaved', '([)]', 'INVALID', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-003', 'deeply nested', '{{[[(())]]}}', 'VALID', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-003', 'never closed', '(((', 'INVALID', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-003', 'closer with nothing open', ']', 'INVALID', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 5),

-- NRP-CODE-004
('NRP-CODE-004', 'sample - clear winner', 'the cat the dog the bird cat', E'the 3\ncat 2\nbird 1', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-004', 'sample - fewer than three words', 'a b', E'a 1\nb 1', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-004', 'single word', 'x', 'x 1', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-004', 'tie broken alphabetically', 'aa aa bb bb cc', E'aa 2\nbb 2\ncc 1', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-004', 'all tied, reverse order in input', 'z y x', E'x 1\ny 1\nz 1', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 5),

-- NRP-CODE-005
('NRP-CODE-005', 'sample - the full report', '', E'Acme Ltd|2|450.00\nBorealis|1|125.50\nCinder Works|0|0.00', 'PUBLIC', 1.00, 'IGNORE_WHITESPACE', 1),
('NRP-CODE-005', 'the customer with no completed orders must appear', '', E'Acme Ltd|2|450.00\nBorealis|1|125.50\nCinder Works|0|0.00', 'HIDDEN', 3.00, 'IGNORE_WHITESPACE', 2),

-- NRP-CODE-006
('NRP-CODE-006', 'sample - value in the middle', E'1 3 5 7 9\n7', '3', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-006', 'sample - first element', E'1 3 5 7 9\n1', '0', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-006', 'last element', E'1 3 5 7 9\n9', '4', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-006', 'absent value', E'1 3 5 7 9\n4', '-1', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-006', 'single element array', E'2\n2', '0', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 5),

-- NRP-CODE-007
('NRP-CODE-007', 'sample - two errors in one minute',
 E'2026-01-05T10:17:32Z ERROR gateway timeout\n2026-01-05T10:17:48Z ERROR gateway timeout\n2026-01-05T10:18:01Z INFO recovered',
 '2026-01-05T10:17 2', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-007', 'sample - non-error lines ignored',
 E'2026-01-05T09:00:01Z WARN retrying\n2026-01-05T09:01:02Z ERROR disk full',
 '2026-01-05T09:01 1', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-007', 'tie goes to the earlier minute',
 E'2026-01-05T11:05:10Z ERROR a\n2026-01-05T11:09:10Z ERROR b',
 '2026-01-05T11:05 1', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-007', 'no error lines at all',
 E'2026-01-05T12:00:00Z INFO started\n2026-01-05T12:00:05Z DEBUG warm',
 'NONE', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-007', 'empty stream', '', 'NONE', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 5),

-- NRP-CODE-008
('NRP-CODE-008', 'sample - first of three pages', '1 20 55', 'offset=0 pages=3 hasNext=true', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-008', 'sample - last page', '3 20 55', 'offset=40 pages=3 hasNext=false', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-008', 'no results is zero pages', '1 20 0', 'offset=0 pages=0 hasNext=false', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-008', 'exact multiple of page size', '2 20 40', 'offset=20 pages=2 hasNext=false', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-008', 'page below one is rejected', '0 20 55', '400', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 5),
('NRP-CODE-008', 'oversized page is rejected, not clamped', '1 500 55', '400', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 6),

-- NRP-CODE-009
('NRP-CODE-009', 'sample - infrastructure failure with attempts left', '1 3 TIMEOUT', 'RETRY', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-009', 'sample - assertion failure', '2 3 ASSERTION_FAILED', 'STOP', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-009', 'final attempt is never retried', '3 3 TIMEOUT', 'STOP', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-009', 'connection reset is retryable', '1 2 CONNECTION_RESET', 'RETRY', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-009', 'a pass is not retried', '1 3 PASS', 'STOP', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 5),
('NRP-CODE-009', 'assertion failure on the first attempt', '1 5 ASSERTION_FAILED', 'STOP', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 6),

-- NRP-CODE-010
('NRP-CODE-010', 'sample - two lines', '[{"price":19.99,"qty":2},{"price":9.99,"qty":1}]', '49.97', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 1),
('NRP-CODE-010', 'sample - empty cart', '[]', '0.00', 'PUBLIC', 1.00, 'TRIMMED_EXACT', 2),
('NRP-CODE-010', 'zero quantity line', '[{"price":5.00,"qty":0},{"price":2.50,"qty":2}]', '5.00', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 3),
('NRP-CODE-010', 'rounding must happen once at the end', '[{"price":0.10,"qty":3},{"price":0.15,"qty":3}]', '0.75', 'HIDDEN', 2.00, 'TRIMMED_EXACT', 4),
('NRP-CODE-010', 'whole-number total still shows two decimals', '[{"price":2.00,"qty":5}]', '10.00', 'HIDDEN', 1.00, 'TRIMMED_EXACT', 5)

) AS v (public_ref, name, stdin, expected_output, visibility, weight, comparison_mode, display_order)
JOIN questions q ON q.public_ref = v.public_ref
JOIN coding_challenges c ON c.question_id = q.id
WHERE NOT EXISTS (
    SELECT 1 FROM coding_test_cases t
    WHERE t.coding_challenge_id = c.id AND t.name = v.name
);

-- ---------------------------------------------------------------------------
-- Reference solutions - ADMIN ONLY
-- ---------------------------------------------------------------------------
-- These exist so a reviewer can see what a correct answer looks like without
-- solving the problem themselves at review time. They are never exposed to a
-- candidate-facing endpoint. Each one also documents the trap in its notes,
-- because the trap is the reason the challenge is in the bank.
INSERT INTO reference_solutions (coding_challenge_id, language, source_code, notes)
SELECT c.id, v.language, v.source_code, v.notes
FROM (VALUES

('NRP-CODE-001', 'PYTHON', $rs$import sys


def main() -> None:
    data = sys.stdin.read().split()
    n = int(data[0])
    values = [int(x) for x in data[1:1 + n]]

    best = second = None
    for value in values:
        if best is None or value > best:
            best, second = value, best
        elif value != best and (second is None or value > second):
            second = value

    print(second if second is not None else "NONE")


main()
$rs$, 'One pass, no sort. The `value != best` guard is what makes a repeated maximum not count as the runner-up.'),

('NRP-CODE-002', 'PYTHON', $rs$import sys


def main() -> None:
    text = sys.stdin.readline().rstrip("\n")

    last_seen: dict[str, int] = {}
    start = 0
    longest = 0
    for index, char in enumerate(text):
        previous = last_seen.get(char)
        if previous is not None and previous >= start:
            start = previous + 1
        last_seen[char] = index
        longest = max(longest, index - start + 1)

    print(longest)


main()
$rs$, 'The `previous >= start` test stops the window start from moving backwards. Without it "abba" reports 3.'),

('NRP-CODE-003', 'JAVASCRIPT', $rs$const input = require('fs').readFileSync(0, 'utf8').split('\n')[0] ?? '';

const closerFor = { '(': ')', '[': ']', '{': '}' };
const stack = [];
let valid = true;

for (const char of input.trim()) {
  if (closerFor[char]) {
    stack.push(closerFor[char]);
  } else if (stack.pop() !== char) {
    valid = false;
    break;
  }
}

console.log(valid && stack.length === 0 ? 'VALID' : 'INVALID');
$rs$, 'Both failure modes: a mismatched pop, and a non-empty stack at the end. Dropping the second check passes "(((".'),

('NRP-CODE-004', 'PYTHON', $rs$import sys
from collections import Counter


def main() -> None:
    words = sys.stdin.readline().split()
    counts = Counter(words)
    ranked = sorted(counts.items(), key=lambda item: (-item[1], item[0]))
    for word, count in ranked[:3]:
        print(f"{word} {count}")


main()
$rs$, 'The sort key `(-count, word)` gives descending frequency with an ascending alphabetical tie-break in one pass. Slicing to three handles the short-input case for free.'),

('NRP-CODE-005', 'SQL', $rs$SELECT c.name,
       COUNT(o.id)                  AS completed_orders,
       COALESCE(SUM(o.amount), 0.00) AS total_value
FROM customers c
LEFT JOIN orders o
       ON o.customer_id = c.id
      AND o.status = 'COMPLETED'
GROUP BY c.id, c.name
ORDER BY completed_orders DESC, c.name ASC;
$rs$, 'The status predicate belongs in the ON clause. In WHERE it would filter out the NULL-extended row for Cinder Works and the report would quietly lose the customer it was written to surface.'),

('NRP-CODE-006', 'PYTHON', $rs$import sys


def binary_search(values: list[int], target: int) -> int:
    low, high = 0, len(values) - 1
    while low <= high:
        mid = (low + high) // 2
        if values[mid] == target:
            return mid
        if values[mid] < target:
            low = mid + 1
        else:
            high = mid - 1
    return -1


def main() -> None:
    lines = sys.stdin.read().splitlines()
    values = [int(x) for x in lines[0].split()]
    target = int(lines[1])
    print(binary_search(values, target))


main()
$rs$, 'The only change is `low < high` to `low <= high`. A submission that rewrites the function wholesale has not shown it can locate a defect.'),

('NRP-CODE-007', 'PYTHON', $rs$import sys
from collections import Counter


def main() -> None:
    counts: Counter[str] = Counter()
    for line in sys.stdin.read().splitlines():
        parts = line.split(None, 2)
        if len(parts) >= 2 and parts[1] == "ERROR":
            counts[parts[0][:16]] += 1

    if not counts:
        print("NONE")
        return

    minute, count = min(counts.items(), key=lambda item: (-item[1], item[0]))
    print(f"{minute} {count}")


main()
$rs$, 'Slicing the timestamp to 16 characters truncates to the minute. The `(-count, minute)` key makes the earliest minute win a tie, and the empty guard keeps min() from raising.'),

('NRP-CODE-008', 'PYTHON', $rs$import sys


def main() -> None:
    page, size, total = (int(x) for x in sys.stdin.read().split())

    if page < 1 or size < 1 or size > 100:
        print(400)
        return

    pages = (total + size - 1) // size
    offset = (page - 1) * size
    has_next = page < pages
    print(f"offset={offset} pages={pages} hasNext={str(has_next).lower()}")


main()
$rs$, 'Ceiling division gives 0 pages for an empty result, which then makes hasNext false on both the empty and the last-page cases without a special branch.'),

('NRP-CODE-009', 'PYTHON', $rs$import sys

RETRYABLE = {"TIMEOUT", "CONNECTION_RESET"}


def main() -> None:
    attempt_raw, max_raw, outcome = sys.stdin.read().split()
    attempt, max_attempts = int(attempt_raw), int(max_raw)

    print("RETRY" if outcome in RETRYABLE and attempt < max_attempts else "STOP")


main()
$rs$, 'The allowlist is the point. An implementation that retries anything other than PASS looks equivalent until an assertion failure is retried into a green run.'),

('NRP-CODE-010', 'TYPESCRIPT', $rs$type CartLine = { price: number; qty: number };

const raw: string = require('fs').readFileSync(0, 'utf8').trim() || '[]';
const lines: CartLine[] = JSON.parse(raw);

const total = lines.reduce((sum, line) => sum + line.price * line.qty, 0);
console.log(total.toFixed(2));
$rs$, 'Accumulate in full precision and format once. Rounding each line first fails the 0.10 x 3 plus 0.15 x 3 case.')

) AS v (public_ref, language, source_code, notes)
JOIN questions q ON q.public_ref = v.public_ref
JOIN coding_challenges c ON c.question_id = q.id
ON CONFLICT (coding_challenge_id, language) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Tags
-- ---------------------------------------------------------------------------
INSERT INTO question_tags (question_id, tag)
SELECT q.id, 'sample-bank'
FROM questions q
WHERE q.public_ref LIKE 'NRP-CODE-%'
ON CONFLICT (question_id, tag) DO NOTHING;

DROP FUNCTION nrp_seed_hash(UUID, TEXT);
DROP FUNCTION nrp_seed_normalize(TEXT);
