@echo off
chcp 65001 >nul
set MAVEN_OPTS=-Dfile.encoding=UTF-8
cd /d "%~dp0"
mvn exec:java -Dexec.mainClass=Main
pause
