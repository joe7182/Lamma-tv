# Makes the key that signs Lamma's releases, once. Run it yourself, in your own terminal:
#
#   powershell -ExecutionPolicy Bypass -File tools\make-release-key.ps1
#
# It asks you for a password (typed hidden, twice), makes the key in your user folder, and writes the small
# file tools/release.sh reads. The password is never shown, never passed on a command line, and never leaves
# this computer. Nothing here belongs in Git.
#
# The key is what lets people who installed Lamma install the next version over it. If the key or its
# password is lost, they must remove Lamma before they can update. Keep a copy somewhere else.
$ErrorActionPreference = 'Stop'

$folder = Join-Path $env:USERPROFILE '.lamma-tv'
$key    = Join-Path $folder 'lamma-release.jks'
$props  = Join-Path $folder 'keystore.properties'

if (Test-Path $key) {
    Write-Host "A release key is already here: $key"
    Write-Host 'Nothing was changed. A new key would stop everyone who installed Lamma from updating.'
    exit 1
}

# keytool comes with Java: the project's own copy first, then JAVA_HOME, then whatever is on the PATH.
$keytool = $null
$own = Get-ChildItem 'C:\dev\lamma-toolchain\java' -Directory -ErrorAction SilentlyContinue |
    ForEach-Object { Join-Path $_.FullName 'bin\keytool.exe' } | Where-Object { Test-Path $_ } | Select-Object -First 1
if ($own) { $keytool = $own }
elseif ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\keytool.exe'))) { $keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe' }
elseif (Get-Command keytool -ErrorAction SilentlyContinue) { $keytool = (Get-Command keytool).Source }
if (-not $keytool) { Write-Host 'keytool was not found. Install Java 17 first.'; exit 1 }

function Read-Hidden($prompt) {
    $secure = Read-Host $prompt -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

Write-Host 'Choose a password for the release key: 12 characters or more, letters and digits only.'
Write-Host 'Write it down somewhere safe before you type it. It cannot be recovered.'
# Asks again until the password fits, saying what was wrong without showing it. An empty answer stops.
while ($true) {
    $first = Read-Hidden 'Password (or just Enter to stop)'
    if ($first.Length -eq 0) { Write-Host 'Stopped. Nothing was made.'; exit 1 }
    if ($first.Length -lt 12) {
        Write-Host "That was $($first.Length) characters; it needs 12 or more. Try again."
        continue
    }
    if ($first -notmatch '^[A-Za-z0-9]+$') {
        Write-Host 'It has a space, a symbol or a non-English letter. Use only A-Z, a-z and 0-9. Try again.'
        continue
    }
    $second = Read-Hidden 'Password again'
    if ($first -cne $second) { Write-Host 'The two did not match. Try again.'; continue }
    break
}

New-Item -ItemType Directory -Force $folder | Out-Null
$env:LAMMA_KEY_PASSWORD = $first
try {
    & $keytool -genkeypair -keystore $key -storetype PKCS12 -alias lamma -keyalg RSA -keysize 4096 `
        -validity 10000 -dname 'CN=Lamma TV' -storepass:env LAMMA_KEY_PASSWORD -keypass:env LAMMA_KEY_PASSWORD
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $key)) { Write-Host 'keytool did not make the key.'; exit 1 }
}
finally { Remove-Item Env:LAMMA_KEY_PASSWORD -ErrorAction SilentlyContinue }

# Written without a byte-order mark: tools/release.sh reads this file line by line.
$lines = @("storeFile=$($key -replace '\\', '/')", "storePassword=$first", 'keyAlias=lamma', "keyPassword=$first")
[IO.File]::WriteAllText($props, ($lines -join "`n") + "`n", (New-Object Text.UTF8Encoding($false)))
$first = $null; $second = $null

Write-Host ''
Write-Host "Made the key:       $key"
Write-Host "Made the settings:  $props   (it holds the password; keep it private)"
Write-Host ''
Write-Host 'Now copy lamma-release.jks to a USB stick or another safe place, and keep the password with it.'
Write-Host 'Then tell Claude the key is ready.'
