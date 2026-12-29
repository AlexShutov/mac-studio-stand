@echo off
setlocal EnableExtensions
cd /d "%~dp0"
call "%~dp0mvnw.cmd" -q -DskipTests package
if errorlevel 1 exit /b 1
echo Built: %~dp0color-picker.jar
exit /b 0
