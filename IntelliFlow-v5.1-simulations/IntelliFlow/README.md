# IntelliFlow – AI Code Review & Learning Platform

A student-focused web application. Submit **Java, Python or C++** code and get a code review, estimated **time & space complexity**, **DSA pattern detection**, a **score**, and a **Learning Mode** with explanations, dry runs, charts and an interactive visualizer. Reviews are saved per user (MySQL) with history, a dashboard and achievement badges.

> **To run it:** read **[HOW_TO_RUN.md](HOW_TO_RUN.md)**. **To host it / install it on a phone:** **[MOBILE.md](MOBILE.md)**. If something fails: **[TROUBLESHOOTING.md](TROUBLESHOOTING.md)**. For your report: **[docs/REPORT_NOTES.md](docs/REPORT_NOTES.md)**.

## What's new in v5.1 – System design, animated
A new **System design** page (top menu, or the "Systems" tab on phones, or the banner on the Home page) with **6 animated simulations**:

| Topic | What students watch and try |
|---|---|
| What happens when you open a website | DNS lookup → TCP → TLS → HTTP; distance, HTTP/1.1 vs HTTP/2 vs HTTP/3, keep-alive |
| Load balancing | round robin vs least-busy vs random, a slow server, crashing a server, health checks |
| Caching | hits and misses, cache size, popular vs equal traffic, LRU vs FIFO eviction |
| Rate limiting | the token bucket: bursts, steady overload, 429 errors |
| Message queues | producers, consumers, a growing backlog, traffic spikes |
| Sharding & consistent hashing | hash mod N vs a hash ring when servers are added or removed |

* **Plays like a video:** every topic is a short story of 4–6 chapters. Captions explain what is happening while messages move across the screen. There is a chapter bar (click to jump), play / pause, previous / next and 0.5× / 1× / 2× speed.
* **Then try it yourself:** sliders and switches on the right change the live simulation (the story pauses automatically, "Back to the story" resumes it). Numbers update live: response times, hit rate, errors, keys moved…
* Key takeaways, real-world examples and an interview tip under every simulation.
* "Stories watched" progress is saved on the device. Runs entirely in the browser (no backend or database changes), works offline once loaded, and loads only when the page is opened.
* The design and colours are unchanged: the new pages use the existing v5 components and colour tokens.
* **Light / dark mode:** a sun / moon button in the top-right corner switches the whole site (including the simulations and charts) between the normal light design and a dark version of it. The choice is remembered on the device; light is the default.

## What's new in v5
* **Starter templates in Code Review (like LeetCode):** the editor opens with a ready-to-fill template for the chosen language (Java `class Main { public static void main(String[] args) { } }`, Python `def main()`, C++ `int main()`). Switching language swaps the template, but your own code is never overwritten. A **Reset to template** link restores it, and the untouched template itself is not analyzed. Nothing else changed from v4.

## What's new in v4 (learner-friendly & mobile-ready)
* **Less overwhelming:** the Result page now shows a score, the two complexities and three tabs (Summary / Improve / Your code); details like the score breakdown are one tap away.
* **Learning Mode redesigned:** a colour-coded topic map, "up next" suggestion, progress tracking (saved on the device), and every lesson split into 4 short steps (Idea → How it works → Dry run → Use it).
* **Visualizer:** Play / Pause, Back / Next, plain-language tips. **Charts** include "how to read this" hints.
* **Mobile-first layout:** bottom tab bar on phones, full-screen assistant, list cards instead of tables, no iOS zoom-on-tap, notch-safe.
* **Installable PWA** (home-screen icon, offline banner) and ready to host or wrap with Capacitor - see **MOBILE.md**.
* The student navigation no longer contains the developer-only "AI setup" page (it moved to the account menu / footer).
* Faster first load (charts library is loaded only when needed).

## What is inside

```
IntelliFlow/
├── backend/                  Spring Boot 3 (Java 17+, Maven)
│   ├── pom.xml
│   └── src/main/java/com/intelliflow/
│       ├── controller/       REST endpoints
│       ├── service/          business logic (reviews, auth, AI, charts, dashboard, badges)
│       ├── dto/              request / response objects
│       ├── entity/           JPA tables: User, CodeReview, Achievement
│       ├── repository/       Spring Data JPA repositories
│       ├── analyzer/         LanguageAnalyzer interface + Java / Python / C++ analyzers
│       ├── complexity/       time & space complexity estimation
│       ├── dsa/              DSA pattern detection
│       ├── learning/         Learning Mode content
│       ├── assistant/        doubt assistant: knowledge base + rate limiter
│       ├── exception/        clean JSON error handling
│       └── config/           Spring Security (BCrypt + signed login tokens), CORS
├── frontend/                 React 18 + Vite + Recharts (mobile-first, installable PWA)
├── database/schema.sql       reference SQL (tables are auto-created)
├── docs/                     report notes, API test file, sample programs
├── HOW_TO_RUN.md             step-by-step run guide
├── MOBILE.md                 host it online / install on phones / Android & iOS wrapper
└── TROUBLESHOOTING.md        errors and fixes
```

## Features (all 6 pages + extras)
Home · Code Review · Review Result · Learning Mode · System design simulations · Review History · Dashboard · Login / Sign up

* One common `LanguageAnalyzer` contract → `JavaAnalyzer`, `PythonAnalyzer`, `CppAnalyzer` (new languages = one new class)
* Estimated time/space complexity (loop nesting, halving loops, recursion shape, sort calls, memory use)
* 12 DSA patterns + Bubble/Selection/Insertion/Merge/Quick sort recognition
* Learning Mode for 16 concepts: explanation, how it works, advantages, improvements, when to use, example, dry run, Input → Processing → Output diagram
* Charts: Big-O growth, complexity table + bar chart, algorithm comparison, step-by-step visualizer (Binary Search, Linear Search, Bubble Sort)
* Score breakdown (Code Quality, Complexity, Readability, DSA Usage, Overall) with a clear explanation
* **AI Doubt Assistant** – a chat button on every page. Students ask doubts in plain English ("why is my complexity O(n²)?", "difference between stack and queue") and get an answer that knows the review or lesson they are looking at. It works **without any API key** (built-in knowledge base from the Learning Mode lessons + FAQ) and becomes more flexible when the optional AI key is set
* Optional AI feedback (labelled **AI-generated**); the app works fully without it
* Spring Security: BCrypt password hashing, signed tokens, protected history/dashboard
* Clean error responses: `{"success": false, "message": "Code cannot be empty."}`

## REST API
| Method | URL | Access |
|---|---|---|
| POST | `/api/reviews/analyze` | public (saved only when logged in) |
| GET | `/api/reviews` · `/api/reviews/{id}` · `/api/reviews/{id}/code` | login |
| GET | `/api/languages` · `/api/health` | public |
| GET | `/api/learning` · `/api/learning/{concept}` | public |
| GET | `/api/charts/growth` · `/api/charts/algorithms?n=1000` · `/api/charts/compare?algorithms=A,B` | public |
| POST | `/api/auth/register` · `/api/auth/login` · GET `/api/auth/me` | public / login |
| GET | `/api/dashboard` | login |
| POST | `/api/assistant/ask` · GET `/api/assistant/status` | public (rate-limited) |

## Using your existing IntelliFlow project instead
This zip contains a complete, ready-to-run project (package `com.intelliflow`). The simplest way is to open the `backend` folder as-is. If you prefer to merge into your own project, copy the folders under `backend/src/main/java/com/intelliflow/` and `backend/src/main/resources/application*.properties` into it and add the dependencies from `backend/pom.xml` (web, data-jpa, security, mysql-connector-j, h2).

## Honest limitations
IntelliFlow is **not a compiler or professional static-analysis tool**. It reads code with rules and patterns, so complexity and pattern results are labelled *Estimated* / *Detected* and may need manual verification.
