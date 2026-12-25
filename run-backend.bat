@echo off
setlocal
if "%MONGODB_URI%"=="" set MONGODB_URI=mongodb://localhost:27017/campus_ecomap
if "%PORT%"=="" set PORT=8082
if "%APP_AUTH_REQUIRED%"=="" set APP_AUTH_REQUIRED=true
if "%APP_USERNAME%"=="" set APP_USERNAME=admin
if "%APP_PASSWORD%"=="" set APP_PASSWORD=admin123
if "%JWT_SECRET%"=="" set JWT_SECRET=replace-this-with-a-random-secret-at-least-32-characters
mvn spring-boot:run
