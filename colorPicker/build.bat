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
mkdir "%TMPBUILD%\classes"
mkdir "%TMPBUILD%\fat"
powershell -NoProfile -Command "$r='%ROOT%'; Get-ChildItem -LiteralPath (Join-Path $r 'src') -Recurse -Filter *.java | ForEach-Object { $_.FullName.Substring($r.Length + 1) } | Set-Content -LiteralPath '%TMPBUILD%\src_list.txt' -Encoding ASCII"

"%JAVAC%" --release 17 -encoding UTF-8 -cp "lib\flatlaf-3.8.jar" -d "%TMPBUILD%\classes" @"%TMPBUILD%\src_list.txt"
if errorlevel 1 goto :fail

powershell -NoProfile -Command "Add-Type -AssemblyName System.IO.Compression.FileSystem; [IO.Compression.ZipFile]::ExtractToDirectory('%ROOT%\lib\flatlaf-3.8.jar', '%TMPBUILD%\fat')"
if errorlevel 1 goto :fail

del /q "%TMPBUILD%\fat\META-INF\MANIFEST.MF" 2>nul
del /q "%TMPBUILD%\fat\module-info.class" 2>nul
xcopy /e /i /y /q "%TMPBUILD%\classes\*" "%TMPBUILD%\fat\" >nul
copy /y "%ROOT%\lib\LICENSE-FlatLaf-Apache-2.0.txt" "%TMPBUILD%\fat\META-INF\LICENSE-FlatLaf-Apache-2.0.txt" >nul

> "%TMPBUILD%\MANIFEST.MF" (
  echo Manifest-Version: 1.0
  echo Main-Class: ru.macstudio.colorpicker.ColorPickerApp
  echo Implementation-Title: Mac Studio Color Picker
  echo Implementation-Version: 1.0
  echo Multi-Release: true
  echo.
)

"%JAR%" --create --file "%ROOT%\color-picker.jar" --manifest "%TMPBUILD%\MANIFEST.MF" -C "%TMPBUILD%\fat" .
if errorlevel 1 goto :fail

rmdir /s /q "%TMPBUILD%"
echo Built: %ROOT%\color-picker.jar
exit /b 0

:fail
echo Build failed. Temp folder: %TMPBUILD%
exit /b 1
