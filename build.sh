#!/bin/sh
# Builds ModSim.jar from the source code (macOS / Linux). Needs a JDK, version 17 or newer.
cd "$(dirname "$0")" || exit 1
rm -rf out && mkdir out
javac --release 17 -encoding UTF-8 -d out $(find src -name '*.java') || { echo "Build failed."; exit 1; }
jar --create --file ModSim.jar --main-class sim.gui.MainWindow -C out . && echo "Built ModSim.jar"
