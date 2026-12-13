@echo off
REM Installs packages (first time only) and starts the React app on http://localhost:5173
cd frontend
if not exist node_modules call npm install
npm run dev
