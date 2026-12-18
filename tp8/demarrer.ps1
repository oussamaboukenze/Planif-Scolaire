$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$java = if ($env:JAVA_HOME) { "$env:JAVA_HOME/bin/java.exe" } else { 'java.exe' }

foreach ($service in 'commandes', 'clients', 'catalogue', 'notification') {
    $module = "$service-service"
    $jar = "$module/target/$module-1.0.jar"
    if (!(Test-Path $jar)) { throw "Construire d'abord le module $module" }

    $processus = Start-Process -FilePath $java -WindowStyle Hidden -PassThru `
        -ArgumentList '-Xmx200m', '-XX:ActiveProcessorCount=2', '-jar', $jar `
        -RedirectStandardOutput "$module/target/service.log" `
        -RedirectStandardError "$module/target/erreurs.log"
    Write-Host "$module PID $($processus.Id) - journal dans $module/target/service.log"
}
