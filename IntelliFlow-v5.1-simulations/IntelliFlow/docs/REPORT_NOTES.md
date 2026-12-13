# IntelliFlow – Material for Your Project Report

Use these notes as raw material for your MCA report (rewrite in your own words). Sections follow a typical report layout.

## 1. Title
**IntelliFlow – AI Code Review & Learning Platform**

## 2. Abstract (draft)
IntelliFlow is a web application for students that reviews source code written in Java, Python or C++. It estimates time and space complexity, detects common Data Structures & Algorithms (DSA) patterns, reports code-quality issues and suggestions, calculates a simple score, and explains the underlying concept in a Learning Mode that includes dry runs, charts and an interactive visualizer. Reviews are stored in a MySQL database so that students can track their progress through a history page, dashboard and achievement badges. The system is built with a React frontend, a Spring Boot REST backend and a modular analyzer architecture; optional AI feedback can be added through an external AI API.

## 3. Problem statement
Students often write code that "works" but do not know its complexity, which DSA pattern it uses, or how to improve it. Online judges only say accepted / rejected. IntelliFlow gives explanatory, learning-oriented feedback in one place.

## 4. Objectives
1. Accept code in Java, Python and C++ through one language-independent API.
2. Provide code review feedback (issues and suggestions).
3. Estimate time and space complexity.
4. Detect DSA patterns and explain *why* they were detected.
5. Provide Learning Mode (explanation, dry run, diagrams) and charts.
6. Store history, scores and achievements per user.
7. Keep the design modular so more languages can be added.

## 5. Technology stack
| Layer | Technology |
|---|---|
| Frontend | React 18, Vite, React Router, Recharts, HTML, CSS, JavaScript |
| Backend | Java 17, Spring Boot 3.3, Spring Web, Spring Data JPA (Hibernate), Spring Security (BCrypt), Maven |
| Database | MySQL 8 (H2 optional for quick demo) |
| AI (optional) | Anthropic Claude Messages API, called from `AiService` |
| Tools | IntelliJ IDEA, Git, GitHub |

## 6. System architecture
```
User → React Frontend → REST API (Spring Boot)
        → Controller → Service → AnalyzerFactory (language handler)
        → Language Analyzer (Java / Python / C++)
             ├─ Complexity Estimator  (LoopScanner + recursion rules + memory rules)
             ├─ DSA Pattern Detector  (regex rules)
             ├─ Issue / Suggestion rules (language specific)
             ├─ Score Calculator
             └─ Learning Engine
        → (optional) AI Service → MySQL (Spring Data JPA) → JSON response
```
**Design points to mention**
* `LanguageAnalyzer` interface (Strategy pattern): `JavaAnalyzer`, `PythonAnalyzer`, `CppAnalyzer` implement it. `AbstractAnalyzer` (Template Method) holds the shared pipeline; each language adds only its own rules.
* `AnalyzerFactory` receives all analyzers via Spring dependency injection and routes by `Language` enum.
* Layered architecture: Controller → Service → Repository → Entity, with DTOs for requests/responses.
* `GlobalExceptionHandler` converts every exception into `{"success": false, "message": "..."}`; stack traces stay in the server log.

## 7. Module description
| Module | Package | Purpose |
|---|---|---|
| Review API | `controller`, `service` | validate request, choose analyzer, save result |
| Analyzers | `analyzer` | Java/Python/C++ review pipeline |
| Complexity | `complexity` | `LoopScanner` (loop nesting & halving loops), `ComplexityEstimator` (recursion, sorting, space) |
| DSA detection | `dsa` | 12 patterns + sorting algorithm recognition |
| Learning | `learning` | 16 concepts with explanation, dry run, diagram data |
| Charts | `service/ChartService` | Big-O growth, algorithm comparison data |
| Authentication | `config`, `service/AuthService` | registration, login, BCrypt, signed tokens |
| History & dashboard | `service/ReviewService`, `DashboardService` | saved reviews, statistics |
| Achievements | `service/AchievementService` | 5 badges |
| AI | `service/AiService` | optional AI feedback, labelled "AI-generated" |

## 8. How the analysis works (important for viva)
1. **Pre-processing** – comments and string contents are removed (`CodeUtils.clean`) so words inside them do not confuse the rules.
2. **Function discovery** – regular expressions find methods/functions and their bodies (brace matching for Java/C++, indentation for Python); self-calls reveal recursion.
3. **Time complexity** – `LoopScanner` walks the code and tracks loop nesting. A loop that halves/doubles a value (`i *= 2`, `n /= 2`, `low = mid + 1`) counts as *log n* instead of *n*. Result is `n^a · (log n)^b`. Recursion is classified: one call + halving → O(log n); two calls + halving + loop → O(n log n); two calls without halving or memoization → O(2ⁿ); tree traversal → O(n); partition/pivot → O(n log n) average, O(n²) worst. Built-in sort calls → O(n log n). The maximum over all methods (excluding `main`) is reported.
4. **Space complexity** – dynamic collections or arrays sized by a variable → O(n); 2-D structures → O(n²); recursion adds call-stack depth.
5. **Pattern detection** – e.g. *Binary Search* = `mid` computed and `low/high` moved to `mid ± 1`; *Two Pointer* = while-loop with one index going up and another going down; *Sliding Window* = add new element / subtract leaving element; *Hashing* = `HashMap`, `dict`, `unordered_map`, …
6. **Issues & suggestions** – language rules (e.g. Java `==` on strings, Python mutable default arguments, C++ `new` without `delete`).
7. **Score** – Overall = 35 % Code Quality + 25 % Complexity + 20 % Readability + 20 % DSA Usage (simple teaching rubric, *not* an industry standard).
8. **Labels** – every part is marked *Estimated*, *Detected (rule-based)*, *Rule-based*, *Pre-written* or *AI-generated*.

## 9. Database design
**users** (`id`, `name`, `email` unique, `password` BCrypt hash, `created_at`)
**code_reviews** (`id`, `user_id`, `language`, `code`, `feedback`, `complexity`, `score`, `created_at` + `problem_title`, `space_complexity`, `detected_patterns`, `result_json`)
**achievements** (`id`, `user_id`, `badge`, `earned_at`, unique(`user_id`,`badge`))
Relationships: one user → many code_reviews, one user → many achievements. (The extra columns in `code_reviews` allow the history and dashboard to load quickly and to re-open a review exactly as it was.) SQL is in `database/schema.sql`.

## 10. REST API list
See the table in `README.md` and the ready-to-run requests in `docs/api-tests.http`.

Example request / response:
```json
POST /api/reviews/analyze
{ "language": "JAVA", "code": "public class Main { ... }" }
→ { "language":"JAVA", "score":96, "timeComplexity":"O(log n)", "spaceComplexity":"O(1)",
    "detectedPatterns":["Array Traversal","Binary Search"], "issues":[], "suggestions":["..."],
    "learning":{ "concept":"Binary Search", ... } }
```
Error example: `{"success": false, "message": "Code cannot be empty."}`

## 10b. Security
BCrypt password hashing · signed HMAC-SHA256 login tokens (7-day expiry) · history and dashboard require login · CORS limited to the frontend address · no stack traces in responses · request size limit (20,000 characters).

## 11. Test cases (for the Testing chapter)
Automated: `backend/src/test/java/com/intelliflow/AnalyzerTests.java` – 17 JUnit tests (run `mvn test`).

| ID | Input | Expected |
|---|---|---|
| T1 | Java iterative binary search | O(log n), O(1), pattern Binary Search |
| T2 | Java bubble sort | O(n²), pattern Bubble Sort |
| T3 | Java recursive Fibonacci | O(2ⁿ), pattern Recursion |
| T4 | Java HashMap Two Sum | O(n) time, O(n) space, pattern Hashing |
| T5 | Java merge sort | O(n log n), Merge Sort, *not* Binary Search |
| T6 | Java code with a missing `}` | issue "Syntax: … never closed" |
| T7 | Java `s == "abc"` | issue about `.equals()` |
| T8 | Python binary search | O(log n), Binary Search |
| T9 | Python `def f(x)` without colon | issue "missing a ':'" |
| T10 | Python nested loops | O(n²) |
| T11 | C++ binary search | O(log n), Binary Search |
| T12 | C++ `std::vector` without `#include <vector>` | issue "Missing header" |
| T13 | Empty code (API) | HTTP 400 `Code cannot be empty.` |
| T14 | Language `RUBY` (API) | HTTP 400 `Unsupported language: RUBY` |
| T15 | History without login | HTTP 401 `Please log in to continue.` |
| T16 | Register twice with one email | HTTP 400 "already registered" |
| T17 | Tampered login token | rejected (401) |

Manual UI test plan: see section 5 of `HOW_TO_RUN.md`. Take screenshots of: Home, Code Review (with code), Review Result, Learning Mode (each tab), History, Dashboard, Login.

## 12. Limitations (be honest – examiners appreciate it)
* Not a compiler: syntax checks are basic (bracket balance, missing colon, missing imports/headers).
* Complexity is *estimated*: calls between user methods are not multiplied; `main()` is ignored; nested loops over a graph may be reported as O(n²) though they are O(V+E); amortised and data-dependent complexity is not understood.
* Pattern detection uses regular expressions and typical variable names; unusual styles may be missed or mis-detected.
* The score is a teaching rubric, not an industry standard.
* AI feedback is optional and depends on an external service.

## 13. Future enhancements
* Replace regular expressions with real parsers (JavaParser, tree-sitter) for deeper analysis.
* More languages (JavaScript, C) by adding new `LanguageAnalyzer` classes.
* More patterns (graphs, dynamic programming, backtracking) and more visualizations.
* Teacher dashboard, class leaderboards, code execution in a sandbox with test cases.

## 14. Conclusion (draft)
IntelliFlow demonstrates a complete layered web application – React UI, Spring Boot REST API, MySQL persistence, secure authentication, modular multi-language analysis, optional AI integration and visual learning tools – and shows how code review can be combined with teaching.
