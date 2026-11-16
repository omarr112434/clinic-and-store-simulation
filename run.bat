@echo off
rem Starts the simulator. Needs Java 17 or newer (see README.md, "Java on drive D:").
cd /d "%~dp0"
call "%~dp0java-env.bat" || (pause & exit /b 1)
if exist "%JAVA_BIN%javaw.exe" (
  start "" "%JAVA_BIN%javaw.exe" -XX:-UsePerfData -jar ModSim.jar
) else (
  "%JAVA_BIN%java.exe" -XX:-UsePerfData -jar ModSim.jar
)
