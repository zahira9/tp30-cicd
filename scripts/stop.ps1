<#
.SYNOPSIS
    Arrete la stack du TP 30.
.DESCRIPTION
    -StopContainers n'arrete que les conteneurs TP30 ;
    -Purge supprime aussi les conteneurs, le reseau et l'image applicative.
    Le volume jenkins_home est conserve sauf avec -RemoveJenkinsHome.
#>
[CmdletBinding()]
param(
    [switch]$Purge,
    [switch]$RemoveJenkinsHome
)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)

if ($Purge) {
    & docker compose down
    & docker rmi tp30-cicd-service:latest tp30-jenkins:latest 2>$null
    if ($RemoveJenkinsHome) {
        & docker volume rm tp30-cicd_jenkins_home 2>$null
    }
} else {
    & docker compose stop
}

& docker ps -a --filter 'name=tp30-' --format '{{.Names}} ({{.Status}})'
Write-Host "[TP30] Stack arretee." -ForegroundColor Green
