$ErrorActionPreference = 'Stop'
Set-Location "$PSScriptRoot\backend"
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://127.0.0.1:5544/avaliacoes'
$env:SPRING_DATASOURCE_USERNAME = 'avaliacoes'
$env:SPRING_DATASOURCE_PASSWORD = 'estudo-local'
$env:SERVER_PORT = '8086'
mvn spring-boot:run
