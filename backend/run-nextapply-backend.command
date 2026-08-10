#!/bin/zsh

cd /Users/user/Downloads/NextApply/backend || exit 1

clear
echo "Starting NextApply backend on port 8080..."
echo

export SPRING_PROFILES_ACTIVE=local
./mvnw spring-boot:run

echo
echo "Backend stopped. Press Enter to close this window."
read
