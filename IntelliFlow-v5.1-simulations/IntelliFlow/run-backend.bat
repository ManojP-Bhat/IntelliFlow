@echo off
REM Starts the Spring Boot backend (needs Maven + JDK 17+ on PATH). Edit DB_PASSWORD first.
cd backend
set DB_PASSWORD=root
mvn spring-boot:run
