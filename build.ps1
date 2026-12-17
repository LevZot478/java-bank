param([ValidateSet('run','test','benchmark')][string]$Mode = 'run', [string]$Jdk = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$javac = 'javac'; $java = 'java'
if ($Jdk) { $javac = Join-Path $Jdk 'bin/javac.exe'; $java = Join-Path $Jdk 'bin/java.exe' }
New-Item -ItemType Directory -Force build | Out-Null
$files = @(Get-ChildItem src,tests -Recurse -Filter *.java | ForEach-Object { $_.FullName })
& $javac -encoding UTF-8 -source 8 -target 8 -d build @files
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
switch ($Mode) {
 'run' { & $java -cp build lab.bank.Main }
 'test' { & $java -cp build lab.bank.BankTests }
 'benchmark' { & $java -cp build lab.bank.Benchmark | Tee-Object -FilePath build/benchmark.csv }
}
exit $LASTEXITCODE
