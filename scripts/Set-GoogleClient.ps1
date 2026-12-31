[CmdletBinding(SupportsShouldProcess)]
param(
    [Parameter(Mandatory)]
    [ValidatePattern('^[0-9]+-[a-zA-Z0-9_-]+\.apps\.googleusercontent\.com\z')]
    [string]$WebClientId,
    [switch]$GitHub
)
$ErrorActionPreference = 'Stop'
$name = 'SHIPGOAL_GOOGLE_WEB_CLIENT_ID'
$dir = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $HOME '.gradle' }
$file = Join-Path $dir 'gradle.properties'
if ($PSCmdlet.ShouldProcess($file, "Set $name")) {
    [IO.Directory]::CreateDirectory($dir) | Out-Null
    $settings = if (Test-Path -LiteralPath $file) { [IO.File]::ReadAllText($file) } else { '' }
    $pattern = "(?m)^[ \t]*$name(?:[ \t:=]+[^\r\n]*)?(?=\r?$)"
    if ($settings -match $pattern) {
        $settings = $settings -replace $pattern, "$name=$WebClientId"
    } else {
        if ($settings -and !$settings.EndsWith("`n")) { $settings += "`r`n" }
        $settings += "$name=$WebClientId`r`n"
    }
    [IO.File]::WriteAllText($file, $settings, [Text.UTF8Encoding]::new($false))
    Write-Output 'Local Google client configured.'
}
if ($GitHub -and $PSCmdlet.ShouldProcess('GitHub Actions', "Set $name")) {
    Push-Location (Join-Path $PSScriptRoot '..')
    try {
        gh variable set $name --body $WebClientId
        if ($LASTEXITCODE) { throw 'GitHub variable update failed. Local configuration remains available.' }
    } finally { Pop-Location }
}
