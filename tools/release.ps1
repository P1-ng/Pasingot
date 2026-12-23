<#
Publishes a new version of Pasingot.

1. Raise versionCode and versionName in app/build.gradle.kts and commit.
2. Run:  .\tools\release.ps1 -Notes "What's new", "Another change"

Needs the signing folder, which exists only on the maker's PC, and a GitHub sign-in that can write
to the repository. Phones accept nothing signed with another key.
#>
param(
    [Parameter(Mandatory)][string[]]$Notes,
    [string]$Tools = 'D:\AndroidDev',
    [string]$Account = 'P1-ng'
)
$ErrorActionPreference = 'Stop'
$repo = 'P1-ng/Pasingot'
$key = '965bb8d8a79cfe576a1128210e8da38b930e14321a44b7710b186fe0108ea38a'
Set-Location (Split-Path $PSScriptRoot)

function Assert-Ok($what) { if ($LASTEXITCODE -ne 0) { throw "$what failed" } }

if (git status --porcelain) { throw 'Commit your changes first, so the release matches the code.' }
$gradle = Get-Content app\build.gradle.kts -Raw
$code = [int][regex]::Match($gradle, 'versionCode = (\d+)').Groups[1].Value
$name = [regex]::Match($gradle, 'versionName = "([\d.]+)"').Groups[1].Value
if (-not $code -or -not $name) { throw 'Could not read the version from app/build.gradle.kts' }

$env:JAVA_HOME = "$Tools\jdk"
$env:GRADLE_USER_HOME = "$Tools\gradle-home"
$env:ANDROID_USER_HOME = "$Tools\android-home"
$env:GH_TOKEN = gh auth token --user $Account
Assert-Ok "GitHub sign-in for $Account"

# Check against what phones already have, so an update can't be missed.
$latest = gh api "repos/$repo/releases" --jq '.[0].tag_name // empty'
Assert-Ok 'Looking up releases'
if ($latest) {
    $old = gh release download $latest --repo $repo --pattern update.json --output - | ConvertFrom-Json
    if ($code -le $old.versionCode) { throw "versionCode must be above $($old.versionCode)" }
}

& "$Tools\gradle\bin\gradle.bat" --project-cache-dir "$Tools\build\pasingot-cache" --console=plain :app:testDebugUnitTest :app:assembleRelease
Assert-Ok 'Build'

$out = "dist\v$name"
New-Item -ItemType Directory -Force $out | Out-Null
Copy-Item "$Tools\build\pasingot-app\outputs\apk\release\app-release.apk" "$out\Pasingot.apk" -Force
$certs = & "$Tools\jdk\bin\java.exe" -jar "$Tools\sdk\build-tools\36.0.0\lib\apksigner.jar" verify --print-certs "$out\Pasingot.apk"
Assert-Ok 'Signature check'
if (-not ($certs -match $key)) { throw 'This APK is not signed with the Pasingot key. Phones would refuse it.' }

$apk = Get-Item "$out\Pasingot.apk"
$hash = (Get-FileHash $apk -Algorithm SHA256).Hash.ToLower()
$json = [ordered]@{ versionCode = $code; versionName = $name; sha256 = $hash; size = $apk.Length; notes = $Notes } | ConvertTo-Json
[IO.File]::WriteAllText("$PWD\$out\update.json", $json)
$body = (($Notes | ForEach-Object { "- $_" }) -join "`n") + "`n`nDownload **Pasingot.apk** below. Needs Android 8.0 or newer.`n`nSHA-256: ``$hash``"
[IO.File]::WriteAllText("$PWD\$out\notes.md", $body)

$head = git rev-parse HEAD
gh api "repos/$repo/commits/$head" --silent
Assert-Ok 'Push your commits first. Finding this commit on GitHub'
gh release create "v$name" "$out\Pasingot.apk" "$out\update.json" --repo $repo --target $head --title "Pasingot $name" --notes-file "$out\notes.md" --latest
Assert-Ok 'Publishing'
"Published https://github.com/$repo/releases/tag/v$name"
