#!/usr/bin/env bash
# Compiles the project and runs all JUnit 5 tests from the command line (Linux or macOS).
set -e
LIB=${JUNIT_LIB:-/usr/share/java}
CP=$LIB/junit-jupiter-api.jar:$LIB/junit-jupiter-params.jar:$LIB/opentest4j.jar:$LIB/apiguardian-api.jar:$LIB/junit-platform-commons.jar
rm -rf out && mkdir out
javac -cp "$CP" -d out $(find src test -name '*.java')
java -jar $LIB/junit-platform-console-standalone.jar --class-path out --scan-class-path --disable-banner --exclude-engine=junit-vintage --details=tree
