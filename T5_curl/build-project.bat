@echo off
chcp 65001 >nul
cd /d "%~dp0"
mvn clean test package
if errorlevel 1 (
  echo Сборка завершилась с ошибкой.
  pause
  exit /b 1
)
echo Готово: target\5orka-ticket-sales-server.jar
pause
