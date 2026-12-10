@echo off
setlocal

cd /d "%~dp0"

git rev-parse --is-inside-work-tree >nul 2>&1
if errorlevel 1 (
    echo [ERROR] This folder is not a Git repository.
    pause
    exit /b 1
)

set /p "COMMIT_MSG=Enter commit message (blank for auto timestamp): "
if "%COMMIT_MSG%"=="" (
    set "COMMIT_MSG=Update repo (%date% %time%)"
)

echo Staging changes...
git add -A
if errorlevel 1 (
    echo [ERROR] git add failed.
    pause
    exit /b 1
)

git diff --cached --quiet
if not errorlevel 1 (
    echo No staged changes to commit.
    pause
    exit /b 0
)

echo Committing...
git commit -m "%COMMIT_MSG%"
if errorlevel 1 (
    echo [ERROR] git commit failed.
    pause
    exit /b 1
)

echo Pushing to origin...
git push
if errorlevel 1 (
    echo [ERROR] git push failed. Check your GitHub auth or remote branch.
    pause
    exit /b 1
)

echo Done! Uploaded to remote repository.
pause
