$ErrorActionPreference = "Stop"

Write-Host "Building MiniDB Engine..."
mvn clean compile

Write-Host ""
Write-Host "Starting MiniDB demo..."
mvn exec:java

Write-Host ""
Write-Host "Done."
