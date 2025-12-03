@echo off
REM Force canonical timezone for JVM
set "JAVA_OPTS=-Duser.timezone=Asia/Kolkata"

for /f "delims=" %%i in ('dir /b api-service\target\*api-service*.jar 2^>nul') do set JAR=%%i
if "%JAR%"=="" (
  echo API jar not found — building...
  call scripts\build.bat
  for /f "delims=" %%i in ('dir /b api-service\target\*api-service*.jar 2^>nul') do set JAR=%%i
)
echo Running API service: %JAR%
java %JAVA_OPTS% -jar api-service\target\%JAR%
