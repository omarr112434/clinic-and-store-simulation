@echo off
rem Used by run.bat, test.bat and build.bat. Finds Java, and keeps Java's temporary
rem files in this project's .tmp folder, so running the project writes nothing to drive C:.
rem Java is looked for in this order:
rem   1. a JDK in this folder: a folder with "jdk" in its name, such as jdk-21.0.13.1-zulu.
rem      The first time a script runs, it is unpacked from jdk-21-windows-x64.zip.
rem   2. the folder in JAVA_HOME
rem   3. the PATH
set "PROJECT_DIR=%~dp0"
if not exist "%PROJECT_DIR%.tmp" mkdir "%PROJECT_DIR%.tmp"
set "TMP=%PROJECT_DIR%.tmp"
set "TEMP=%PROJECT_DIR%.tmp"
call :find_jdk
if not defined JAVA_BIN if exist "%PROJECT_DIR%jdk-21-windows-x64.zip" call :unpack_jdk
if not defined JAVA_BIN if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_BIN=%JAVA_HOME%\bin\"
if not defined JAVA_BIN for %%J in (java.exe) do if not "%%~$PATH:J"=="" set "JAVA_BIN=%%~dp$PATH:J"
if not defined JAVA_BIN (
  echo Java was not found, and jdk-21-windows-x64.zip is not in this folder.
  echo See README.md, "Java on drive D:".
  exit /b 1
)
exit /b 0

:find_jdk
rem Sets JAVA_BIN to the bin folder of a JDK inside the project folder, if there is one.
set "JAVA_BIN="
for /d %%D in ("%PROJECT_DIR%*jdk*") do (
  if exist "%%~fD\bin\java.exe" set "JAVA_BIN=%%~fD\bin\"
  for /d %%E in ("%%~fD\jdk*") do if exist "%%~fE\bin\java.exe" set "JAVA_BIN=%%~fE\bin\"
)
exit /b 0

:unpack_jdk
rem Unpacks the JDK into .tmp first and moves it into place only when it is complete,
rem so a window closed half-way never leaves a broken Java behind.
echo First run: unpacking Java from jdk-21-windows-x64.zip into this folder.
echo This happens only once and takes about a minute...
if exist "%PROJECT_DIR%.tmp\jdk-unpack" rmdir /s /q "%PROJECT_DIR%.tmp\jdk-unpack"
mkdir "%PROJECT_DIR%.tmp\jdk-unpack"
if exist "%SystemRoot%\System32\tar.exe" (
  "%SystemRoot%\System32\tar.exe" -xf "%PROJECT_DIR%jdk-21-windows-x64.zip" -C "%PROJECT_DIR%.tmp\jdk-unpack"
) else (
  set "PSModuleAnalysisCachePath=%PROJECT_DIR%.tmp\ps-cache"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -LiteralPath '%PROJECT_DIR%jdk-21-windows-x64.zip' -DestinationPath '%PROJECT_DIR%.tmp\jdk-unpack' -Force"
)
if errorlevel 1 goto unpack_failed
for /d %%D in ("%PROJECT_DIR%.tmp\jdk-unpack\*jdk*") do (
  if exist "%%~fD\bin\java.exe" if exist "%%~fD\lib\modules" move "%%~fD" "%PROJECT_DIR%%%~nxD" >nul
)
call :find_jdk
if not defined JAVA_BIN goto unpack_failed
echo Java is ready.
exit /b 0

:unpack_failed
echo Unpacking failed. Unzip jdk-21-windows-x64.zip into this folder by hand: right-click it, Extract All.
exit /b 0
