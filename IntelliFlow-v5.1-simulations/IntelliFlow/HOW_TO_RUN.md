# How to Run IntelliFlow

IntelliFlow has **two parts** that run at the same time:

| Part | Folder | Technology | Address |
|---|---|---|---|
| Backend (REST API) | `backend/` | Java + Spring Boot + MySQL | http://localhost:8080 |
| Frontend (the web UI) | `frontend/` | React (Vite) | http://localhost:5173 |

You open the **frontend** in the browser. It talks to the backend automatically.
If something goes wrong, open **TROUBLESHOOTING.md**. To use it on a phone or host it online, open **MOBILE.md**.

---

## 1. Install the required software (one time)

| Software | Version | Check it with | Download |
|---|---|---|---|
| JDK (Java) | **17 or newer** (21 is fine) | `java -version` | https://adoptium.net |
| Node.js | **18 or newer** (LTS) | `node -v` and `npm -v` | https://nodejs.org |
| MySQL Server | 8.x (or skip it, see "No MySQL" below) | `mysql --version` | https://dev.mysql.com/downloads/mysql/ |
| IntelliJ IDEA | Community or Ultimate | – | https://www.jetbrains.com/idea/ |
| Maven | **Not needed separately** – IntelliJ has Maven built in | – | – |

---

## 2. Start the database (MySQL)

1. Make sure the MySQL service is **running** (Windows: press `Win + R`, type `services.msc`, find *MySQL80*, status must be *Running*).
2. Remember your MySQL **root password**.
3. You do **not** have to create a database or tables. The backend creates the database `intelliflow` and all tables by itself on first start.

The backend uses user `root` and password `root` by default. If your password is different, use **one** of these:

* **IntelliJ:** Run → Edit Configurations → select *IntelliFlowApplication* → *Environment variables* → add `DB_PASSWORD=your_password`
* **or** edit `backend/src/main/resources/application.properties` and change `${DB_PASSWORD:root}` to `${DB_PASSWORD:your_password}`

### No MySQL installed? (quick alternative)
Run the backend with the **h2** profile. It stores data in a local file (`backend/data/`) and needs no installation:

* IntelliJ: Run → Edit Configurations → *Active profiles:* `h2`
* Command line: `mvn spring-boot:run -Dspring-boot.run.profiles=h2`
* Windows: double-click `run-backend-h2.bat`

---

## 3. Run the backend (Spring Boot)

### Option A – IntelliJ IDEA (recommended)
1. **File → Open…** and choose the **`backend`** folder (the one that contains `pom.xml`) – *not* the outer IntelliFlow folder.
2. Click **Trust Project**. Wait until the bottom bar finishes “Resolving dependencies / Indexing” (first time takes a few minutes and needs internet).
3. Check the JDK: **File → Project Structure → Project → SDK = 17 or newer**.
4. Open `src/main/java/com/intelliflow/IntelliFlowApplication.java` and click the green ▶ next to `main`.
5. Wait for this line in the console:

```
Started IntelliFlowApplication in 6.5 seconds
Tomcat started on port 8080
```

6. Test it – open this in your browser: **http://localhost:8080/api/health**

Expected output:
```json
{"status":"UP","app":"IntelliFlow"}
```

### Option B – Command line
```bash
cd backend
mvn spring-boot:run
```
(Requires Maven installed. On Windows you can also double-click `run-backend.bat`; on Mac/Linux use `./run-backend.sh`.)

**Leave this window open** while you use the app.

---

## 4. Run the frontend (React)

Open a **new terminal** (keep the backend running):

```bash
cd frontend
npm install        # first time only (takes 1-2 minutes)
npm run dev
```

Expected output:
```
  VITE v5.x  ready in 500 ms
  ➜  Local:   http://localhost:5173/
```

Now open **http://localhost:5173** in your browser. 🎉

(Windows shortcut: double-click `run-frontend.bat`. Mac/Linux: `./run-frontend.sh`.)

---

## 5. Try it – a 5-minute test plan

| # | What to do | Expected result |
|---|---|---|
| 1 | Open **Code Review**, language **Java**, choose sample **Binary Search**, click **Analyze Code** | Score ≈ 96, Time **O(log n)**, Space **O(1)**, pattern **Binary Search** |
| 2 | Language **Python** → sample **Bubble Sort** | Time **O(n²)**, pattern **Bubble Sort**, suggestion to use built-in sort |
| 3 | Language **C++** → sample **Quick Sort** | Time **O(n log n) average, O(n²) worst case**, pattern **Quick Sort** |
| 4 | Java → sample **Fibonacci (recursion)** | Time **O(2ⁿ)**, suggestion about memoization |
| 5 | Click **Analyze Code** with an empty editor | Red message: *Code cannot be empty.* |
| 6 | Click **Sign up**, create an account | You land on the Dashboard |
| 7 | Analyze any sample again | Review is **saved**, badge **First Review** appears |
| 8 | Open **My Reviews**, click a row | The complete old analysis opens |
| 9 | Open **Dashboard** | Totals, average score, charts, badges |
| 10 | Open **Learning Mode** → tabs *Concept, Visualizer, Growth chart, Complexity, Compare* | Explanations, step-by-step animation, charts |
| 11 | Click **💬 Ask a doubt** on a review result and tap *Why is my time complexity …?* | An answer that uses your own review, labelled *Your review* |
| 12 | Ask *Explain binary search with an example* | A lesson with a dry run, labelled *Knowledge base*, with an *Open lesson* link |

More sample programs are in `docs/sample-code/` (copy & paste them into the editor).

---

## 6. Optional: turn on AI feedback

The app works fully **without** AI (rule-based review). To add the extra “AI feedback” box and the AI mode of the doubt assistant:

1. Create an account at https://console.anthropic.com (the developer **Console** – a Claude.ai chat subscription does *not* include API access). New accounts may receive a small one-time trial credit; otherwise add a few dollars under **Billing**.
2. **Settings → API keys → Create key**, copy the key (`sk-ant-...`, shown only once).
3. In the `backend` folder (next to `pom.xml`) create a file named exactly **`.env`** (copy `backend/.env.example`):
   ```
   ANTHROPIC_API_KEY=sk-ant-your-key-here
   ```
   No quotes, no spaces around `=`, and make sure Windows did not save it as `.env.txt`. The file is git-ignored.
   *Alternative:* IntelliJ → Edit Configurations → Environment variables → `ANTHROPIC_API_KEY=sk-ant-...`, or PowerShell `$env:ANTHROPIC_API_KEY="sk-ant-..."`.
4. **Restart the backend** (keys are read at start-up).
5. Open **AI Setup** in the app menu → the status should say *AI is ON* → click **Test connection**.

Results now show an **AI-generated** section. If the AI is unreachable, the normal review still works.
The default model is `claude-haiku-5-5` (Anthropic's cheapest). To use another one set `INTELLIFLOW_AI_MODEL` in the same `.env` file.
The same `.env` file can also hold `DB_USERNAME` and `DB_PASSWORD`.

## 6b. Using the AI Doubt Assistant

A blue **💬 Ask a doubt** button appears at the bottom-right of every page. Click it and type a doubt, or tap one of the suggested questions.

* **Without any key** (default): it answers from the built-in knowledge base – the sixteen Learning Mode lessons, Big-O and complexity doubts, common Java / Python / C++ doubts, and how to use IntelliFlow. The panel header says *Knowledge base*.
* **With the AI key** (section 6): it also uses the AI service for open-ended questions. The header says *AI + knowledge base* and AI answers are labelled **AI-generated**. If the AI is unreachable, the assistant silently falls back to the knowledge base, so it never stops working.
* **It knows what you are looking at.** Open a review result and ask *"Why is my time complexity O(n²)?"*, *"How can I improve this code?"* or *"What does my score mean?"* – the answer uses your own review. Open a lesson in Learning Mode and ask *"show an example"* – it answers about that lesson.
* Each visitor / student can ask **20 questions per 10 minutes** (change `intelliflow.assistant.rate-limit` in `application.properties`). Questions can be up to 1,000 characters.

Try these: *What is Big-O notation?* · *Explain binary search with an example* · *Difference between stack and queue* · *How to reverse a linked list* · *Why do I get stack overflow in recursion?*

---

## 7. Run the automated tests (for your report)

```bash
cd backend
mvn test
```
Expected: `Tests run: 34, Failures: 0, Errors: 0`. These tests check the analyzers (complexity, patterns, syntax checks), language parsing, the learning content, chart data, token security and the doubt assistant (answers, review context, rate limit, validation). They need no database and no API key.

In IntelliJ you can also right-click `src/test/java/com/intelliflow/AnalyzerTests.java` → **Run**.

You can test the API without the UI using `docs/api-tests.http` (open it in IntelliJ and click ▶ next to a request).

---

## 8. Stopping everything
Press **Ctrl + C** in each terminal (or the red ■ in IntelliJ).

## 9. Optional: production build of the frontend
```bash
cd frontend
npm run build      # creates frontend/dist  (static files)
```
Set `VITE_API_URL=https://your-backend-address` in `frontend/.env` before building if the backend is hosted elsewhere. Also add your site address to `intelliflow.cors.allowed-origins` in `application.properties`, and set a strong `JWT_SECRET` environment variable.
