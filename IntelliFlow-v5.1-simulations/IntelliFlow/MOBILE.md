# IntelliFlow on phones (hosting & installing)

The v4 frontend is **mobile-first**: on a phone it shows a bottom tab bar, full-screen assistant, list layouts instead of tables, and 16 px form fields (so iPhones do not zoom in when you tap a box). It is also a **Progressive Web App (PWA)**, so it can be installed on a phone's home screen and looks the same as in the browser.

Pick the option that fits you. **Option 1 is enough for most projects and demos.**

---

## Option 1 – Host it and "Add to Home Screen" (recommended)

You need two things online: the **backend** (Spring Boot) and the **frontend** (static files).

### 1. Host the backend
Deploy `backend/` anywhere that runs Java 17 (Render, Railway, a VPS, Azure ...). Set these environment variables there:

| Variable | Value |
|---|---|
| `CORS_ORIGINS` | the address of your hosted frontend, e.g. `https://intelliflow.example.com` |
| `JWT_SECRET` | a long random text (change the default!) |
| `DB_USERNAME` / `DB_PASSWORD` | your database login (or use the `h2` profile for a demo) |
| `ANTHROPIC_API_KEY` | optional, only for AI features |

Check `https://YOUR-BACKEND/api/health` shows `{"status":"UP","app":"IntelliFlow"}`.

### 2. Build and host the frontend
```bash
cd frontend
cp .env.example .env        # then edit .env:  VITE_API_URL=https://YOUR-BACKEND   (no trailing slash)
npm install
npm run build               # creates frontend/dist
```
Upload the **contents of `frontend/dist`** to any static host (Netlify, Vercel, Cloudflare Pages, GitHub Pages, Firebase Hosting ...).

* **Netlify:** works as-is (`public/_redirects` is included).
* **Vercel:** works as-is (`vercel.json` is included).
* **Other hosts:** make sure every unknown path (e.g. `/learning`) returns `index.html`, otherwise refreshing a page gives "404".
* **HTTPS is required** for installing the app and for the offline support. All the hosts above give you HTTPS automatically.

### 3. Install on the phone
* **Android (Chrome):** open the site → menu ⋮ → **Install app** (an *Install* banner may also appear on the Home page).
* **iPhone (Safari):** open the site → Share button → **Add to Home Screen**.

It now opens full-screen with its own icon, and the app shell loads instantly. Reviews, lessons and charts still need an internet connection, and the app shows an "offline" banner when the phone has none.

---

## Option 2 – A real Android / iOS app (Capacitor wrapper)

Use this only if you need an app-store style `.apk` / `.ipa`. It wraps the same built frontend, so the design does not change.

```bash
cd frontend
# .env must contain VITE_API_URL=https://YOUR-BACKEND  (a phone app cannot use "localhost")
npm install
npm install @capacitor/core @capacitor/cli @capacitor/android @capacitor/ios
npx cap init IntelliFlow com.yourname.intelliflow --web-dir=dist
npm run build
npx cap add android          # and/or: npx cap add ios   (iOS needs a Mac with Xcode)
npx cap sync
npx cap open android         # opens Android Studio -> press Run
```
After every frontend change: `npm run build && npx cap sync`.
The backend already allows the Capacitor origins (`capacitor://localhost`, `https://localhost`, `http://localhost`); you only need to deploy the backend with HTTPS.

---

## Testing on your own phone while developing
Phone and computer must be on the same Wi-Fi.
```bash
cd frontend
npm run dev:phone      # prints a "Network:" address such as http://192.168.1.20:5173
```
Open that address on the phone. API calls go through the dev server, so nothing else needs changing.

---

## What keeps the design identical on every phone
* One layout for all screen sizes (phone first, columns added on wider screens) – nothing is "desktop only".
* Safe-area handling for notches and the iPhone home bar (`viewport-fit=cover` + `env(safe-area-inset-*)`).
* Form fields are 16 px, so iOS never zooms the page when you tap into them.
* System fonts only – no downloads, so text looks right immediately and offline.
* The service worker caches only the app files. **API calls are never cached**, so you never see stale reviews. After you deploy a new version, phones pick it up the next time the app is opened with internet.
