$ErrorActionPreference = "Stop"
$mvn = if (Test-Path ".\mvnw.cmd") { ".\mvnw.cmd" } else { "mvn" }
$cpFile = "target/test-cp.txt"
& $mvn -q test-compile dependency:build-classpath "-Dmdep.outputFile=$cpFile" "-DincludeScope=test"
try {
    $cp = "target\classes;target\test-classes;" + (Get-Content $cpFile -Raw).Trim()
    java -Xms256m -Xmx1024m -XX:+UseG1GC -cp $cp com.yubi.bond.benchmark.BondPricingBenchmark
} finally {
    Remove-Item $cpFile -ErrorAction SilentlyContinue
}
