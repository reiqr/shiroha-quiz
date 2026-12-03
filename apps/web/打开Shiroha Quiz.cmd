@echo off
chcp 65001 >nul
cd /d "%~dp0"

rem =====================================================================
rem  Shiroha Quiz - Web edition launcher (Windows)
rem
rem  Why not just double-click index.html:
rem    OCR and PDF parsing rely on Web Worker and ES modules, which
rem    browsers refuse to load over file://. Opening index.html directly
rem    still allows practice, but those two features break, and the data
rem    is saved under a different origin than the one used here.
rem
rem  Windows PowerShell serves the app and handles WebDAV requests.
rem  It listens on exactly http://127.0.0.1:51735
rem    Do not change the port: browsers isolate storage by
rem    scheme + host + port, so another port means another origin and
rem    the existing question bank would no longer be visible.
rem
rem  Keep this file ASCII-only on purpose.
rem    cmd.exe reads batch files by byte offset. Non-ASCII bytes under
rem    chcp 65001 make it lose sync and execute fragments of the comments
rem    as commands. All Chinese text lives in serve.ps1 instead.
rem =====================================================================

set "PORT=51735"
set "URL=http://127.0.0.1:%PORT%/index.html"
rem Reuse a compatible server. Keep an older server running until the user closes it.
powershell -NoProfile -ExecutionPolicy Bypass -Command "try { $r = Invoke-WebRequest -UseBasicParsing -TimeoutSec 1 '%URL%'; if ($r.Headers['X-Shiroha-WebDAV'] -eq '1') { exit 0 }; exit 2 } catch { if ($_.Exception.Response) { exit 2 }; exit 1 }" >nul 2>nul

if errorlevel 2 (
  echo Port %PORT% is in use. Close the old Shiroha Quiz server window and run this launcher again.
  pause
  exit /b 1
)

if errorlevel 1 (
  start "Shiroha Quiz Local Server" /min powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0serve.ps1" -Port %PORT%
  rem ping, not timeout: timeout fails when stdin is redirected
  ping -n 3 127.0.0.1 >nul
)

start "" "%URL%"
