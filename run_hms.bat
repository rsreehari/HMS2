@echo off
setlocal ENABLEDELAYEDEXPANSION
cd /d %~dp0

if not exist hms\build_run.cmd (
  echo Could not find hms\build_run.cmd. Make sure the project is in the HMS2\hms folder.
  pause
  exit /b 1
)

call hms\build_run.cmd
echo.
echo If the app did not open, check error messages above.
pause


