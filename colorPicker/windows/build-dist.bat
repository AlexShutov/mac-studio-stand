@echo off
setlocal EnableExtensions
call "%~dp0..\build.bat"
if errorlevel 1 exit /b 1
if not exist "%~dp0dist" mkdir "%~dp0dist"
copy /y "%~dp0..\color-picker.jar" "%~dp0dist\color-picker.jar" >nul
if errorlevel 1 exit /b 1
if exist "%~dp0..\runtime" (
  if exist "%~dp0runtime" rmdir /s /q "%~dp0runtime"
  xcopy /e /i /q "%~dp0..\runtime" "%~dp0runtime" >nul
  if errorlevel 1 exit /b 1
)
endlocal
