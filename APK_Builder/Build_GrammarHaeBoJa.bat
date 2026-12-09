@echo off
setlocal EnableExtensions DisableDelayedExpansion
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Build_GrammarHaeBoJa.ps1" %*
set "BUILD_EXIT=%ERRORLEVEL%"
if /i not "%~1"=="-NonInteractiveBuild" pause
exit /b %BUILD_EXIT%
