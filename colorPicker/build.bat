@echo off
setlocal EnableExtensions
cd /d "%~dp0"
set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"

set "JAVAC=%ROOT%\runtime\bin\javac.exe"
set "JAR=%ROOT%\runtime\bin\jar.exe"
if not exist "%JAVAC%" (
  if defined JAVA_HOME (
    set "JAVAC=%JAVA_HOME%\bin\javac.exe"
    set "JAR=%JAVA_HOME%\bin\jar.exe"
  ) else (
    set "JAVAC=javac"
    set "JAR=jar"
  )
)

set "TMPBUILD=%TEMP%\color_picker_build"
if exist "%TMPBUILD%" rmdir /s /q "%TMPBUILD%"
mkdir "%TMPBUILD%"

powershell -NoProfile -ExecutionPolicy Bypass -File "%ROOT%\tools\build_step.ps1" -Root "%ROOT%" -Tmp "%TMPBUILD%" -Javac "%JAVAC%" -Jar "%JAR%"
if errorlevel 1 (
  echo Build failed. Temp folder: %TMPBUILD%
  exit /b 1
)
rmdir /s /q "%TMPBUILD%"
echo Built: %ROOT%\color-picker.jar
exit /b 0
