[CmdletBinding(SupportsShouldProcess)]
param(
    [Parameter(Mandatory)]
    [ValidateSet('free','premium')]
    [string]$Edition,
    [Parameter(Mandatory)]
    [string]$Version
)
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    if ((git branch --show-current) -ne 'main' -or $LASTEXITCODE) { throw 'Switch to main first.' }
    if ((git status --porcelain) -or $LASTEXITCODE) { throw 'A clean working tree is required.' }
    git fetch origin main --tags
    if ($LASTEXITCODE) { throw 'Fetch failed.' }
    $sha = git rev-parse HEAD
    if (!$sha -or $sha -ne (git rev-parse origin/main)) { throw 'Update main before tagging.' }
    $tag = "$($Edition.ToLowerInvariant())-v$Version"
    if ($tag -cnotmatch '^(free|premium)-v([1-9][0-9]{0,3})\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})\z' -or
        ([version]$Version -gt [version]'2100.0.0')) { throw 'Invalid release version.' }
    $tags = git tag --list "$($Edition.ToLowerInvariant())-v*"
    if ($LASTEXITCODE) { throw 'Cannot read tags.' }
    foreach ($previous in $tags) {
        if ($previous -match '-v([0-9]+\.[0-9]+\.[0-9]+)$' -and [version]$Matches[1] -ge [version]$Version) {
            throw "Version must be newer than $previous"
        }
    }
    $result = gh api "repos/{owner}/{repo}/actions/workflows/android-ci.yml/runs?branch=main&event=push&head_sha=$sha&per_page=1" --jq '.workflow_runs[0].conclusion'
    if ($LASTEXITCODE -or $result -ne 'success') { throw 'A successful push CI on main is required.' }
    if ($PSCmdlet.ShouldProcess("$tag at $sha", 'Create and push immutable release tag')) {
        git tag -a $tag $sha -m "ShipGoal $tag"
        if ($LASTEXITCODE) { throw 'Cannot create tag.' }
        git push origin "refs/tags/$tag"
        if ($LASTEXITCODE) { throw 'Push failed. The tag still exists locally.' }
    }
} finally {
    Pop-Location
}
