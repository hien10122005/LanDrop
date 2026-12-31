$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Check($step) { if ($LASTEXITCODE -ne 0) { throw "$step failed with exit code $LASTEXITCODE" } }

$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$bt = "$sdk\build-tools\36.1.0"
$jdk = (Get-ChildItem "C:\Program Files\Java\jdk-*" | Sort-Object Name -Descending | Select-Object -First 1).FullName
$gradle = (Get-ChildItem "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.3.1-bin\*\gradle-9.3.1\bin\gradle.bat" | Select-Object -First 1).FullName
if (-not $gradle) { throw "Gradle 9.3.1 distribution not found in ~/.gradle/wrapper/dists" }

$keys = "$env:LOCALAPPDATA\LanDrop\signing"
New-Item -ItemType Directory -Force $keys, ..\release | Out-Null
if (!(Test-Path "$keys\release.p12") -and !(Test-Path "$keys\password.xml")) {
    $secret = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    ConvertTo-SecureString $secret -AsPlainText -Force | Export-Clixml "$keys\password.xml"
}

$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
& $gradle assembleRelease --no-daemon; Check "gradle assembleRelease"

$unsignedApk = Get-ChildItem "build\outputs\apk\release\*-unsigned.apk" | Select-Object -First 1
if (-not $unsignedApk) { throw "Release unsigned APK not produced under build/outputs/apk/release" }

$alignedApk = "build\LanDrop-aligned.apk"
Remove-Item $alignedApk -ErrorAction SilentlyContinue
& "$bt\zipalign.exe" -f -p 4 $unsignedApk.FullName $alignedApk; Check "zipalign"

$env:LAN_SIGN_PASS = [Net.NetworkCredential]::new('', (Import-Clixml "$keys\password.xml")).Password
try {
    if (!(Test-Path "$keys\release.p12")) {
        & "$jdk\bin\keytool.exe" -genkeypair -keystore "$keys\release.p12" -storetype PKCS12 -storepass:env LAN_SIGN_PASS -alias landrop -keyalg RSA -keysize 3072 -validity 10950 -dname "CN=LanDrop Local, O=LanDrop, C=VN"; Check "keytool"
    }
    $signedApk = "..\release\LanDrop-Android.apk"
    & "$jdk\bin\java.exe" -jar "$bt\lib\apksigner.jar" sign --ks "$keys\release.p12" --ks-pass env:LAN_SIGN_PASS --ks-key-alias landrop --v4-signing-enabled false --out $signedApk $alignedApk; Check "apksigner sign"
    & "$jdk\bin\java.exe" -jar "$bt\lib\apksigner.jar" verify --verbose --print-certs $signedApk; Check "apksigner verify"
    & "$bt\aapt.exe" dump badging $signedApk | Select-String 'package:|sdkVersion|launchable-activity'
    $sizeMb = [Math]::Round((Get-Item $signedApk).Length / 1MB, 2)
    Write-Output "APK ready: $signedApk ($sizeMb MB)"
} finally {
    Remove-Item Env:\LAN_SIGN_PASS -ErrorAction SilentlyContinue
}
