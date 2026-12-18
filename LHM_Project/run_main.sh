#!/usr/bin/env bash
# Compiles the production code and runs the scenarios in lhm.app.Main.
set -e
rm -rf out_main && mkdir out_main
javac -d out_main $(find src -name '*.java')
java -cp out_main lhm.app.Main
