@echo off
rem Builds ModSim.jar from the source code. Needs a JDK (not just a JRE), version 17 or newer.
cd /d "%~dp0"
call "%~dp0java-env.bat" || (pause & exit /b 1)
if not exist "%JAVA_BIN%javac.exe" (
  echo The Java found in "%JAVA_BIN%" has no javac, so it can run the simulator but not build it.
  echo Unzip the Temurin JDK into this folder - see README.md, "Java on drive D:".
  pause
  exit /b 1
)
if exist out rmdir /s /q out
mkdir out
"%JAVA_BIN%javac.exe" -J-XX:-UsePerfData --release 17 -encoding UTF-8 -d out src\sim\core\*.java src\sim\clinic\*.java src\sim\store\*.java src\sim\gui\*.java src\sim\test\*.java
if errorlevel 1 (
  echo Build failed.
  pause
  exit /b 1
)
"%JAVA_BIN%jar.exe" -J-XX:-UsePerfData --create --file ModSim.jar --main-class sim.gui.MainWindow -C out .
echo Built ModSim.jar
pause
