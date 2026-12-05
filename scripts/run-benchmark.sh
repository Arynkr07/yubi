#!/usr/bin/env sh
set -eu
MVN_CMD="./mvnw"
if [ ! -x "$MVN_CMD" ]; then
  MVN_CMD="mvn"
fi
CP_FILE="target/test-cp.txt"
"$MVN_CMD" -q test-compile dependency:build-classpath -Dmdep.outputFile="$CP_FILE" -DincludeScope=test
CP="target/classes:target/test-classes:$(cat "$CP_FILE")"
rm -f "$CP_FILE"
exec java -Xms256m -Xmx1024m -XX:+UseG1GC -cp "$CP" com.yubi.bond.benchmark.BondPricingBenchmark
