#!/bin/sh
# Starts the simulator (macOS / Linux).
cd "$(dirname "$0")" || exit 1
java -jar ModSim.jar
