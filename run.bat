@echo off
setlocal

set ROOT_DIR=%~dp0
set BUILD_DIR=%ROOT_DIR%out
set SOURCES_FILE=%BUILD_DIR%\sources.txt

if not exist "%BUILD_DIR%" mkdir "%BUILD_DIR%"

if exist "%SOURCES_FILE%" del "%SOURCES_FILE%"
for /r "%ROOT_DIR%src\main\java" %%f in (*.java) do (
    echo %%f>> "%SOURCES_FILE%"
)

javac -encoding UTF-8 -d "%BUILD_DIR%" @"%SOURCES_FILE%"
if errorlevel 1 exit /b 1

java -cp "%BUILD_DIR%" client.Main
