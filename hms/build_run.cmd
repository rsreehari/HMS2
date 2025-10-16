@echo off
setlocal ENABLEDELAYEDEXPANSION
cd /d %~dp0

REM Ensure lib folder and driver exist
if not exist lib mkdir lib
if not exist lib\mysql-connector-j-9.0.0.jar (
  echo Downloading MySQL Connector/J 9.0.0...
  powershell -NoProfile -Command "Invoke-WebRequest -UseBasicParsing -Uri 'https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/9.0.0/mysql-connector-j-9.0.0.jar' -OutFile 'lib/mysql-connector-j-9.0.0.jar'" || goto :error
)

REM Collect sources
if exist sources.txt del /q sources.txt
for /R src\main\java %%f in (*.java) do echo %%f>> sources.txt
if not exist out mkdir out

echo Compiling sources...
javac -cp lib\mysql-connector-j-9.0.0.jar -d out @sources.txt || goto :error

REM Copy resources
xcopy /E /I /Y src\main\resources out >nul

echo Launching app...
start "HMS" java -cp out;lib\mysql-connector-j-9.0.0.jar com.hms.App
exit /b 0

:error
echo Build or run failed. Ensure Java is installed and try again.
exit /b 1


