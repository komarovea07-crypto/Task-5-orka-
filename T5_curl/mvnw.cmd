@echo off
where mvn >nul 2>nul
if %ERRORLEVEL% EQU 0 (mvn %*) else (echo Maven is not installed. Install Apache Maven 3.8+ and retry. & exit /b 1)
