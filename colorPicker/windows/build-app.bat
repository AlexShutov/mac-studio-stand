@echo off
setlocal EnableExtensions
set "ROOT=%~dp0.."
set "JDK=%ROOT%\runtime\jdk"
if not exist "%JDK%\bin\jpackage.exe" (
  if defined JAVA_HOME set "JDK=%JAVA_HOME%"
)
if not exist "%JDK%\bin\jpackage.exe" (
  echo build-app.bat: JDK с jpackage не найден: %JDK% >&2
  exit /b 1
)
call "%ROOT%\build.bat"
if errorlevel 1 exit /b 1

set "ICON=%ROOT%\assets\app_icon.ico"
"%JDK%\bin\java.exe" "-Djava.awt.headless=true" -cp "%ROOT%\color-picker.jar" "%ROOT%\tools\RenderIconIco.java" "%ICON%"
if errorlevel 1 exit /b 1

set "STAGE=%TEMP%\colorpicker-jpackage-%RANDOM%%RANDOM%"
if exist "%STAGE%" rmdir /s /q "%STAGE%"
mkdir "%STAGE%\input"
copy /y "%ROOT%\color-picker.jar" "%STAGE%\input\color-picker.jar" >nul
if errorlevel 1 exit /b 1

if not exist "%~dp0dist" mkdir "%~dp0dist"
if exist "%~dp0dist\Mac Studio Color Picker" rmdir /s /q "%~dp0dist\Mac Studio Color Picker"

"%JDK%\bin\jpackage.exe" --type app-image --dest "%~dp0dist" --name "Mac Studio Color Picker" ^
  --input "%STAGE%\input" --main-jar color-picker.jar ^
  --main-class ru.macstudio.colorpicker.ColorPickerApp --app-version 1.0 ^
  --vendor "Mac Studio" --icon "%ICON%" ^
  --add-modules java.base,java.desktop,java.prefs,java.logging,jdk.unsupported ^
  --java-options "-Dcolorpicker.app=true"
set "APP_RESULT=%ERRORLEVEL%"
rmdir /s /q "%STAGE%"
if not "%APP_RESULT%"=="0" exit /b %APP_RESULT%
echo App image: %~dp0dist\Mac Studio Color Picker\Mac Studio Color Picker.exe
endlocal
