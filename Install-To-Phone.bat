@echo off
setlocal
echo ===================================================
echo   Media Downloader - Install APK to Android Device
echo ===================================================
echo.
set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
set "APK=%~dp0app\build\outputs\apk\debug\app-debug.apk"

if not exist "%APK%" (
    echo [ERROR] APK not found at %APK%
    echo Please run build first.
    pause
    exit /b 1
)

echo Checking for connected Android devices...
"%ADB%" devices
echo.
echo Installing APK to device...
"%ADB%" install -r "%APK%"

if %ERRORLEVEL% equ 0 (
    echo.
    echo [SUCCESS] Media Downloader installed successfully!
    echo Launching app...
    "%ADB%" shell am start -n com.antigravity.mediadownloader/.MainActivity
) else (
    echo.
    echo [NOTE] If installation failed, make sure:
    echo   1. Your phone is connected via USB.
    echo   2. "USB Debugging" is enabled in Developer Options.
    echo   3. You tapped "Allow" on the USB Debugging prompt on your phone screen.
)

echo.
pause
