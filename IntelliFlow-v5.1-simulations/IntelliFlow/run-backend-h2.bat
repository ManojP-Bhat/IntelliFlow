@echo off
REM Starts the backend WITHOUT MySQL (uses a local H2 file database).
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=h2
