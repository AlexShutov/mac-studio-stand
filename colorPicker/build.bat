@echo off
setlocal EnableExtensions
cd /d "%~dp0"
if not defined JAVA_HOME (
  if exist "%~dp0runtime\jdk\bin\javac.exe" (
    for %%I in ("%~dp0runtime\jdk") do set "JAVA_HOME=%%~fI"
  ) else if exist "%~dp0runtime\bin\javac.exe" (
    for %%I in ("%~dp0runtime") do set "JAVA_HOME=%%~fI"
    set "JAVA_TOOL_OPTIONS=-Djdk.tls.client.protocols=TLSv1.2"
    set "MAVEN_OPTS=-Djdk.tls.client.protocols=TLSv1.2"
  )
)
call "%~dp0mvnw.cmd" -q -DskipTests package
if errorlevel 1 exit /b 1
echo Built: %~dp0color-picker.jar
exit /b 0
