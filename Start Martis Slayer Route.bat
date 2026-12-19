@echo off
title Marti's Slayer Route - RuneLite
cd /d "%~dp0"
if exist "C:\Program Files\Java\jdk-17\bin\java.exe" set "JAVA_HOME=C:\Program Files\Java\jdk-17"
echo Starting RuneLite with Marti's Slayer Route. The first start downloads RuneLite and can take a few minutes.
echo Keep this window open while you play.
call gradlew.bat run
if errorlevel 1 (
  echo.
  echo It did not start. The error is shown above.
  pause
)
