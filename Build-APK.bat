@echo off
setlocal
echo ===================================================
echo   Media Downloader - Build Debug APK
echo ===================================================
echo.
cd /d "%~dp0"
call gradlew.bat assembleDebug
if %ERRORLEVEL% equ 0 (
    echo.
    echo [SUCCESS] APK compiled at:
    echo %~dp0app\build\outputs\apk\debug\app-debug.apk
) else (
    echo.
    echo [ERROR] Build encountered an error.
)
echo.
pause
