@echo off
rem Runs the verification checks (core, store, clinic and experiments) and keeps the window open.
cd /d "%~dp0"
call "%~dp0java-env.bat" || (pause & exit /b 1)
"%JAVA_BIN%java.exe" -XX:-UsePerfData -cp ModSim.jar sim.test.CoreSelfTest
"%JAVA_BIN%java.exe" -XX:-UsePerfData -cp ModSim.jar sim.test.StoreSelfTest
"%JAVA_BIN%java.exe" -XX:-UsePerfData -cp ModSim.jar sim.test.ClinicSelfTest
"%JAVA_BIN%java.exe" -XX:-UsePerfData -cp ModSim.jar sim.test.ExperimentSelfTest
pause
