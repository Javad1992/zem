@echo off
set VERSION=9.9.3
set BASE=%USERPROFILE%\.gradle\zemme-wrapper\gradle-%VERSION%
if not exist "%BASE%\bin\gradle.bat" (
  if not exist "%USERPROFILE%\.gradle\zemme-wrapper" mkdir "%USERPROFILE%\.gradle\zemme-wrapper"
  powershell -NoProfile -Command "Invoke-WebRequest -Uri https://services.gradle.org/distributions/gradle-%VERSION%-bin.zip -OutFile $env:TEMP\gradle-%VERSION%-bin.zip; Expand-Archive -Force $env:TEMP\gradle-%VERSION%-bin.zip %USERPROFILE%\.gradle\zemme-wrapper"
)
call "%BASE%\bin\gradle.bat" -p "%~dp0" %*
