4@echo off
setlocal

cd /d "%~dp0"

git rev-parse --is-inside-work-tree >nul 2>&1
if errorlevel 1 (
    echo [ERROR] This folder is not a Git repository.
    pause
    exit /b 1
)

echo Fetching and pulling latest changes from origin...
git pull --rebase
if errorlevel 1 (
    echo [ERROR] git pull --rebase failed. Resolve any merge conflicts or check uncommitted changes.
    pause
    exit /b 1
)

echo Done! Local repository is up to date.
pause
