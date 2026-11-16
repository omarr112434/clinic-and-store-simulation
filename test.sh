#!/bin/sh
# Runs the verification checks (macOS / Linux).
cd "$(dirname "$0")" || exit 1
java -cp ModSim.jar sim.test.CoreSelfTest && java -cp ModSim.jar sim.test.StoreSelfTest && java -cp ModSim.jar sim.test.ClinicSelfTest && java -cp ModSim.jar sim.test.ExperimentSelfTest
