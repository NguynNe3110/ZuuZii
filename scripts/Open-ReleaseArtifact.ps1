param([Parameter(Mandatory)][string]$Path)
$ErrorActionPreference = 'Stop'
$inputFile = (Resolve-Path -LiteralPath $Path).Path
if ((Split-Path -Leaf $inputFile) -notmatch '^ShipGoal-(free|premium)-v[0-9]+\.[0-9]+\.[0-9]+\.zip\.gpg$') {
    throw 'Select the ShipGoal-<edition>-vX.Y.Z.zip.gpg file inside the Actions download.'
}
$edition = $Matches[1]
$destination = [IO.Path]::ChangeExtension($inputFile, $null)
if (Test-Path -LiteralPath $destination) { throw "Already exists: $destination" }
$gpg = Join-Path $env:ProgramFiles 'Git\usr\bin\gpg.exe'
if (!(Test-Path $gpg)) { $gpg = (Get-Command gpg).Source }
$pass = Get-Content "$HOME\.shipgoal\upload-keys\$edition-artifact.dpapi" | ConvertTo-SecureString
$temp = "$destination.$([guid]::NewGuid()).tmp"
try {
    # PowerShell's native pipeline adds CRLF. GPG on Linux reads LF only.
    $start = [Diagnostics.ProcessStartInfo]::new()
    $start.FileName = $gpg
    $start.Arguments = '--batch --no-symkey-cache --pinentry-mode loopback --passphrase-fd 0 --output "{0}" --decrypt "{1}"' -f $temp,$inputFile
    $start.UseShellExecute = $false
    $start.RedirectStandardInput = $true
    $process = [Diagnostics.Process]::Start($start)
    $process.StandardInput.Write(([pscredential]::new('artifact',$pass)).GetNetworkCredential().Password)
    $process.StandardInput.Close()
    $process.WaitForExit()
    if ($process.ExitCode) { throw 'Decryption failed.' }
    Move-Item -LiteralPath $temp -Destination $destination
    Write-Output $destination
} finally {
    if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp }
}
