@echo off
echo Building project (api-service + worker) ...
mvn -B -e clean package
echo Build completed.
