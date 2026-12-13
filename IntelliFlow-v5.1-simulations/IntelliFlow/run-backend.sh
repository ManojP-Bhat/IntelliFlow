#!/usr/bin/env bash
# Starts the backend with MySQL. Usage: DB_PASSWORD=yourpass ./run-backend.sh   (add "h2" to skip MySQL)
cd "$(dirname "$0")/backend"
if [ "$1" = "h2" ]; then mvn spring-boot:run -Dspring-boot.run.profiles=h2; else mvn spring-boot:run; fi
