# IntelliFlow – If Something Goes Wrong

Find your error message below (use Ctrl + F). Most problems are one of four things:
**MySQL not running · wrong MySQL password · port already used · old Java/Node version.**

> **Golden rule for reading errors:** in the IntelliJ console, scroll to the **first line that says `Caused by:`** –
> that line (not the huge stack trace) tells you the real reason.

Quick health checks:

| Check | Command / URL | Good result |
|---|---|---|
| Java version | `java -version` | 17 or higher |
| Node version | `node -v` | v18 or higher |
| Backend alive | open http://localhost:8080/api/health | `{"status":"UP","app":"IntelliFlow"}` |
| Frontend alive | open http://localhost:5173 | IntelliFlow home page |

---

## A. Backend (Spring Boot / IntelliJ) problems

### A1. `Communications link failure` / `Connection refused: connect` / `Unable to obtain connection`
**Cause:** MySQL is not running (or not on port 3306).
**Fix:**
1. Windows: `Win + R` → `services.msc` → start **MySQL80**. (XAMPP users: start MySQL in the XAMPP panel.)
2. Mac: `brew services start mysql`  ·  Linux: `sudo systemctl start mysql`
3. Still failing? Skip MySQL for now and use the built-in database: run with **Active profiles = `h2`** (see HOW_TO_RUN.md, section 2).

### A2. `Access denied for user 'root'@'localhost' (using password: YES)` (or `NO`)
**Cause:** the MySQL password in the project is wrong.
**Fix:** set your real password – IntelliJ → Run → Edit Configurations → Environment variables → `DB_PASSWORD=your_real_password`.
If you use a different user, also add `DB_USERNAME=your_user`.
Test your password in a terminal: `mysql -u root -p`.

### A3. `Unknown database 'intelliflow'` or `CREATE command denied`
**Cause:** the MySQL user may not be allowed to create databases.
**Fix:** create it yourself once, then restart the backend:
```sql
CREATE DATABASE intelliflow CHARACTER SET utf8mb4;
```

### A4. `Public Key Retrieval is not allowed`
Already handled in the default URL. If you edited `spring.datasource.url`, make sure it still ends with
`?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`.

### A5. `Web server failed to start. Port 8080 was already in use.`
**Cause:** another program (or an old copy of IntelliFlow) uses port 8080.
**Fix (Windows):**
```
netstat -ano | findstr :8080
taskkill /PID <the number in the last column> /F
```
Mac/Linux: `lsof -i :8080` then `kill -9 <PID>`.
Or change the port: in `application.properties` set `server.port=8081` **and** in `frontend/vite.config.js` change the proxy target to `http://localhost:8081`.
(Also check that IntelliJ doesn't have two backend runs open – stop the old one with the red ■.)

### A6. `release version 17 not supported` / `invalid target release: 17` / `Unsupported class file major version`
**Cause:** IntelliJ or Maven is using an old (or too new) JDK.
**Fix:**
1. File → Project Structure → Project → **SDK: 17 or 21** (download one with *Add SDK → Download JDK*).
2. File → Settings → Build, Execution, Deployment → Build Tools → **Maven → Importing → JDK for importer = same JDK**; and *Compiler → Java Compiler → Project bytecode version = 17*.
3. Click the Maven tab (right side) → **Reload All Maven Projects** (circular arrows).
Very new JDKs (24+) may not work with this Spring Boot version – use **JDK 17 or 21**.

### A7. `Could not transfer artifact ...` / `Could not resolve dependencies` / `Plugin ... not found`
**Cause:** Maven cannot download libraries (no internet, proxy, or an interrupted download).
**Fix:** connect to the internet → Maven tab → **Reload**. If still failing, delete the half-downloaded folder `C:\Users\<you>\.m2\repository` (Mac/Linux: `~/.m2/repository`) and reload. Behind a college proxy: ask for the proxy settings and add them in IntelliJ → Settings → Maven.

### A8. Red underlines / `Cannot resolve symbol 'springframework'` / `package ... does not exist`
**Fix:** you probably opened the wrong folder. **Open the `backend` folder** (it contains `pom.xml`). Then Maven tab → **Reload**. If it persists: File → **Invalidate Caches… → Invalidate and Restart**.

### A9. `Failed to configure a DataSource: 'url' attribute is not specified`
**Cause:** the backend was started from the wrong folder, so `application.properties` was not found.
**Fix:** open/run the **`backend`** project (not the parent folder).

### A10. `Schema-validation: missing table` / `Table 'intelliflow.xxx' doesn't exist` / strange column errors
**Cause:** tables were created by an older version.
**Fix (you lose saved reviews):** in MySQL run `DROP DATABASE intelliflow;` and restart the backend – it recreates everything.
(H2 profile: stop the backend and delete the folder `backend/data`.)

### A11. H2 profile: `Database may be already in use`
Another backend is still running. Stop all backend runs (red ■), then start one. If needed, delete `backend/data`.

### A12. `Error creating bean ... UnsatisfiedDependencyException`
Read the **first `Caused by:`** line. It is almost always a database problem (A1/A2) – fix that and the bean error disappears.

### A13. The AI feedback box says “turned off” or “unavailable right now: …”
Open **AI Setup** in the app: it shows whether the backend has a key and has a **Test connection** button. The sentence after “unavailable right now:” is the real reason:

| Message | Fix |
|---|---|
| “AI feedback is turned off” | The backend has no key. Create `backend/.env` with `ANTHROPIC_API_KEY=...` and **restart the backend** (HOW_TO_RUN.md section 6). Check the file is not named `.env.txt`. |
| “the API key was rejected” | The key is incomplete, has spaces/quotes, or was deleted. Create a new key in the Console. |
| “the Anthropic account has no credit left” | Add credit under Billing in https://console.anthropic.com. |
| “the model name was not found” | You set `INTELLIFLOW_AI_MODEL` to a name that does not exist – remove it to use the default `claude-haiku-5-5`. |
| “could not reach the AI service” | No internet / firewall / college proxy. The normal review still works. |

The backend console also prints `AI call failed: HTTP …` with the same reason. This is **not** a bug in your code – the normal review always works.

### A14. `mvn: command not found` (command line)
Maven isn't installed – use **IntelliJ** (it has Maven built in), or install Maven from https://maven.apache.org.

### A15. `mvn test` fails
Read the line `expected <...> but was <...>`. If you edited analyzer rules, the expected values in `src/test/java/com/intelliflow/AnalyzerTests.java` may need updating. Make sure you run it from the `backend` folder.

---

## B. Frontend (React / npm) problems

### B1. `'npm' is not recognized` / `npm: command not found`
Install Node.js LTS from https://nodejs.org, then **close and reopen** the terminal.

### B2. PowerShell: `npm.ps1 cannot be loaded because running scripts is disabled`
Run PowerShell as normal user and execute: `Set-ExecutionPolicy RemoteSigned -Scope CurrentUser` (answer *Y*), or use **Command Prompt** instead.

### B3. `npm install` fails (`ERESOLVE`, `EACCES`, `ETIMEDOUT`, `network`)
1. Check the internet / proxy.
2. Delete the `node_modules` folder and the file `package-lock.json`, then run again.
3. Try: `npm install --legacy-peer-deps`
4. Mac/Linux `EACCES`: don't use `sudo npm`; fix permissions or use *nvm*.

### B4. `Vite requires Node.js version 18+` / `SyntaxError: Unexpected token '?'`
Your Node is too old. Install the current LTS version from https://nodejs.org.

### B5. Red banner “**Cannot reach the IntelliFlow backend. Make sure it is running on http://localhost:8080.**”
1. Is the backend running? Open http://localhost:8080/api/health.
2. If you changed the backend port, update `frontend/vite.config.js` (`target`) and restart `npm run dev`.
3. Always use **http://localhost:5173** (the Vite address), not a file opened by double-click.

### B6. Browser console shows `CORS policy` / `blocked by CORS`
Use `npm run dev` and open the Vite address – requests go through the built-in proxy and CORS is not involved.
If you host the frontend elsewhere, add that address to `intelliflow.cors.allowed-origins` in `application.properties` (comma-separated) and set `VITE_API_URL` (see `frontend/.env.example`).

### B7. `Port 5173 is already in use`
Vite will offer 5174 – that is fine, open the address it prints. (Or close the other terminal running `npm run dev`.)

### B8. Blank white page
Press **F12 → Console** and read the red error. Usually: `npm install` was not completed → run it again, then `npm run dev`.

### B9. “Please log in to continue.” appears suddenly
Your login expired (tokens last 7 days) or the backend `JWT_SECRET` was changed. Just **log in again**.

### B12. I am logged in, but my reviews are not saved / My Reviews is empty
First look at the result page, then at the **backend console**:

| What you see | Meaning | Fix |
|---|---|---|
| Red message “Your session has expired. Please log in again.” | The browser still held an old login token: it expired (7 days), the backend `JWT_SECRET` changed, or the database was dropped / switched between **MySQL and H2** (the user id in the token no longer exists). | Log in again (register again if the database was recreated). |
| Yellow message “…could not be saved to your history (database problem)” | The login is fine, the **database rejected the insert**. | In the backend console find the line `Could not save review` and read the first `Caused by:` under it (see below). |
| Blue message “not saved because you are not logged in” | You really are logged out. | Log in. |

Typical `Caused by:` lines for the database case:
* `Data too long for column 'code'` (or another column) → the table was created by an older version. Run `DROP DATABASE intelliflow;` (H2: delete `backend/data`) and restart (see A10).
* `Incorrect string value: '\xE2\x86\x92' ... for column` → the MySQL/MariaDB database is **not utf8mb4** (common with XAMPP/MariaDB). Fix:
  ```sql
  ALTER DATABASE intelliflow CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  ALTER TABLE code_reviews CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  ALTER TABLE achievements CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  ```
* `Connection ... refused` / `Access denied` → see A1 / A2.

Check what is really stored: `SELECT id, user_id, language, score, created_at FROM code_reviews ORDER BY id DESC LIMIT 5;`

### B10. “This email is already registered. Please log in.”
That email has an account – use **Login**. (Fresh start: drop the database, see A10.)

### B11. “Code is too long (maximum 20000 characters)”
Submit a smaller program (one solution at a time).

---

## C. “The result looks wrong” (not a bug – how the analyzer works)

IntelliFlow reads your code with **rules and patterns; it does not run it and it is not a compiler**. That is why every result is labelled *Estimated*, *Detected* or *Rule-based*.

| You see | Why it can happen |
|---|---|
| Complexity is higher/lower than you expect | Calls between your own methods are not multiplied, `main()` is ignored, graph BFS/DFS with nested loops looks like O(n²) but may be O(V+E). Verify manually. |
| A pattern is missing | Unusual variable names or coding styles are not recognised. Typical names (`low/high/mid`, `left/right`, `stack`, `queue`, `window`) work best. |
| A pattern is detected that you did not intend | Rules are hints, not proof – read the “Why:” text under the pattern. |
| “Missing import / header” but your code compiles | The check only knows common classes; your own classes with the same name are skipped, but unusual setups may trigger it. |
| Score differs from what you expect | The score is a simple teaching rubric (see “How is this score calculated?”), not an industry standard. |

---

## D. AI Doubt Assistant problems

### D1. I do not see the “💬 Ask a doubt” button
Hard-refresh the page (**Ctrl + Shift + R**). If the frontend was updated, stop `npm run dev`, run `npm install` once and start it again.

### D2. The assistant says “I could not find a specific answer…”
Normal when no AI key is set: the assistant only knows the Learning Mode lessons, Big-O / complexity doubts, common Java / Python / C++ doubts and how to use IntelliFlow. Rephrase (for example “Explain binary search with an example”), or ask the administrator to enable the AI mode (set `ANTHROPIC_API_KEY`, see HOW_TO_RUN.md section 6).

### D3. Red message “Cannot reach the IntelliFlow backend…” inside the chat
The back end is not running or not on port 8080. Open http://localhost:8080/api/assistant/status – you should see `{"aiEnabled":false,"mode":"Knowledge base"}`.

### D4. Answer ends with “(The AI assistant is not available right now, so this answer comes from the built-in knowledge base.)”
The AI key is set, but the AI call failed (wrong key, no credit, no internet, or timeout). The answer is still correct – it comes from the built-in knowledge base. Check the key, your credit and the internet connection; look for `AI chat returned HTTP …` in the back-end console.

### D5. “You are asking questions too quickly. Please wait a few minutes and try again.” (HTTP 429)
Each student / visitor can ask 20 questions per 10 minutes. Wait a few minutes, or raise `intelliflow.assistant.rate-limit` in `application.properties` and restart the back end.

### D6. The assistant answers about the wrong thing
The assistant uses the page you are on: on a review result it assumes questions are about *your review*, in Learning Mode about the *open lesson*. Name the topic in your question (“Explain hashing”) to get a lesson answer from any page, or use the 🗑 button to clear the chat.

---

## E. Still stuck? What to send me

Copy and send **all** of these – then the problem can be fixed quickly:
1. **Which step** you were doing (e.g. “starting the backend in IntelliJ”).
2. The **first `Caused by:` line** (backend) or the **red console error / terminal text** (frontend).
3. Your versions: output of `java -version`, `node -v`, and whether you use **MySQL** or the **h2** profile.
4. A screenshot of the error if possible.

> Note: the project was tested by compiling the analysis engine and running its 34 unit tests (analyzers and doubt assistant), type-checking the Spring layers, and driving the real React UI in a browser against the real analyzers. Starting Spring Boot with a real MySQL could not be done in the build environment, so if the **first backend start** shows an error, send me the first `Caused by:` line and I will fix it.
