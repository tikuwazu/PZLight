param([Parameter(Mandatory=$true)][string]$Jdk,[Parameter(Mandatory=$true)][string]$Game,[string]$Viewpoint,[string]$IsoDll)
$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot
$tmp=Join-Path $root ('build-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory "$tmp\agent","$tmp\test" | Out-Null
Push-Location $tmp
try {
  & rustc.exe --edition 2021 -C opt-level=3 -C panic=abort -C target-feature=+crt-static --crate-type cdylib "$PSScriptRoot\kernels.rs" -o "$tmp\PZKernels.dll"
  if($LASTEXITCODE){throw 'rustc'}
  (Get-FileHash "$tmp\PZKernels.dll").Hash | Set-Content agent\kernels.sha256 -Encoding ascii
  if(!$IsoDll){$IsoDll=Join-Path $root "VulkanDev\PZIsoVk.dll"}
  if(Test-Path -LiteralPath $IsoDll){
    New-Item -ItemType Directory VulkanDev | Out-Null
    Copy-Item -LiteralPath $IsoDll -Destination VulkanDev\PZIsoVk.dll
    (Get-FileHash VulkanDev\PZIsoVk.dll).Hash | Set-Content agent\iso.sha256 -Encoding ascii
  }
  "Premain-Class: pzlight.Light" | Set-Content manifest -Encoding ascii
  & "$Jdk\bin\javac.exe" --release 25 -encoding UTF-8 -proc:none -cp "$Game\projectzomboid.jar" -d agent "$PSScriptRoot\VkDraw.java" "$PSScriptRoot\ViewBridge.java" "$PSScriptRoot\RustPath.java" "$PSScriptRoot\MemberMath.java" "$PSScriptRoot\Hot.java" "$PSScriptRoot\Live.java" "$PSScriptRoot\Road.java" "$PSScriptRoot\VehicleHooks.java" "$PSScriptRoot\VehicleStats.java" "$PSScriptRoot\Pulse.java" "$PSScriptRoot\Batch.java" "$PSScriptRoot\Evidence.java" "$PSScriptRoot\AnimCache.java" "$PSScriptRoot\StreamRead.java" "$PSScriptRoot\Kernels.java" "$PSScriptRoot\GlStream.java" "$PSScriptRoot\IsoBatch.java" "$PSScriptRoot\Loading.java" "$PSScriptRoot\LoadIndex.java" "$PSScriptRoot\XmlParent.java" "$PSScriptRoot\FrameTimes.java" "$PSScriptRoot\Mip.java" "$PSScriptRoot\Swap.java" "$PSScriptRoot\Physics.java" "$PSScriptRoot\Shaders.java" "$PSScriptRoot\Rally.java" "$PSScriptRoot\Work.java" "$PSScriptRoot\Fast.java" "$PSScriptRoot\Engine.java" "$PSScriptRoot\LuaOps.java" "$PSScriptRoot\LuaStats.java" "$PSScriptRoot\Profile.java" "$PSScriptRoot\Meter.java" "$PSScriptRoot\Light.java" "$PSScriptRoot\Check.java"
  if($LASTEXITCODE){throw 'compile'}
  & "$Jdk\bin\jar.exe" cfm Light.jar manifest -C agent .
  if($LASTEXITCODE){throw 'jar'}
  & "$env:windir\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /reference:System.Web.Extensions.dll /reference:System.IO.Compression.dll /reference:System.IO.Compression.FileSystem.dll /target:winexe /platform:x64 /codepage:65001 /out:PZLight.exe "$PSScriptRoot\Launcher.cs" "$PSScriptRoot\ReleaseUpdate.cs" "$PSScriptRoot\InstallLinks.cs"
  if($LASTEXITCODE){throw 'launcher'}
  if($Game -and $Viewpoint){
    $cp="test;Light.jar;$Game\projectzomboid.jar;$Viewpoint"
    & "$Jdk\bin\javac.exe" --release 25 -cp $cp -d test -proc:none -encoding UTF-8 "$PSScriptRoot\Release24Test.java" "$PSScriptRoot\Release23Test.java" "$PSScriptRoot\Release22Test.java" "$PSScriptRoot\Release21Test.java" "$PSScriptRoot\EvidenceTest.java" "$PSScriptRoot\Release20Test.java" "$PSScriptRoot\Release17Test.java" "$PSScriptRoot\Release16Test.java" "$PSScriptRoot\Release15Test.java" "$PSScriptRoot\Release14Test.java" "$PSScriptRoot\Release13Test.java" "$PSScriptRoot\DecodeCheck.java" "$PSScriptRoot\IsoBench.java" "$PSScriptRoot\IsoCheck.java" "$PSScriptRoot\LowTest.java" "$PSScriptRoot\NativeTest.java" "$PSScriptRoot\StreamBench.java" "$PSScriptRoot\ScriptCheck.java" "$PSScriptRoot\Check4.java" "$PSScriptRoot\DeepTest.java" "$PSScriptRoot\EngineTest.java" "$PSScriptRoot\Core.java" "$PSScriptRoot\Bench.java" "$PSScriptRoot\Verify.java"
    if($LASTEXITCODE){throw 'test compile'}
    $java="$Game\jre64\bin\java.exe"
    & $java -Xverify:all -cp $cp pzlight.Verify
    if($LASTEXITCODE){throw 'verify'}
    & $java -Xverify:all -cp $cp pzlight.Release15Test
    if($LASTEXITCODE){throw '1.5 offline'}
    # Validate definition as well as generation (including debug metadata).
    $previousProfile=$env:PZLIGHT_PROFILE
    $previousBackend=$env:PZLIGHT_BACKEND
    try{
        $env:PZLIGHT_PROFILE='cpu';$env:PZLIGHT_BACKEND='auto'
        & $java -Xverify:all --enable-native-access=ALL-UNNAMED -javaagent:Light.jar=test -cp "Light.jar;$Game\projectzomboid.jar;$Viewpoint" pzlight.Check
        if($LASTEXITCODE){throw 'offline class loading'}
        $result=Get-Content -LiteralPath diagnostic.log
        if(($result -match '^(unavailable |skip |disabled (?!groups))') -or !($result -match 'Offline check complete') -or !($result -match '^applied zombie/scripting/objects/VehicleScript ')){throw 'class loading failure, see diagnostic.log'}
        Copy-Item -LiteralPath diagnostic.log -Destination offline23.log
    }finally{$env:PZLIGHT_PROFILE=$previousProfile;$env:PZLIGHT_BACKEND=$previousBackend}
    $savedBackend=$env:PZLIGHT_BACKEND
    try{
        foreach($backend in 'auto','nativevk'){
            $env:PZLIGHT_BACKEND=$backend
            & $java -Xverify:all -javaagent:Light.jar=test -cp $cp pzlight.Release16Test
            if($LASTEXITCODE){throw "1.6 offline $backend"}
        }
    }finally{$env:PZLIGHT_BACKEND=$savedBackend}
    # Core is a test-only stub. Use the installed numeric pool in the same test
    # package so signed and unsigned classes never mix within zombie.core.
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive=[IO.Compression.ZipFile]::OpenRead("$Game\projectzomboid.jar")
    try{
        $entry=$archive.GetEntry("zombie/core/BoxedStaticValues.class")
        [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,"$tmp\test\zombie\core\BoxedStaticValues.class",$false)
    }finally{$archive.Dispose()}
    & $java -Xverify:all -javaagent:Light.jar=test -cp $cp pzlight.Release22Test
    if($LASTEXITCODE){throw "2.2 offline"}
    & $java -Xverify:all -javaagent:Light.jar=test -cp $cp pzlight.Release24Test
    if($LASTEXITCODE){throw "2.4 offline"}
    $roadRef=& $java -Xverify:all -cp $cp pzlight.Release23Test
    if($LASTEXITCODE){throw '2.3 reference'}
    $roadActual=& $java -Xverify:all -javaagent:Light.jar=test -cp $cp pzlight.Release23Test
    if($LASTEXITCODE -or ($roadActual -join '') -ne ($roadRef -join '')){throw '2.3 differential'}
    $roadActual
    $reference=& $java -Xverify:all -cp $cp pzlight.Release21Test script
    if($LASTEXITCODE){throw 'Lua reference'}
    $actual=& $java -Xverify:all -javaagent:Light.jar=test -cp $cp pzlight.Release21Test script
    if($LASTEXITCODE -or ($reference -join '') -ne ($actual -join '')){throw 'Lua differential'}
    $actual
    & $java -Xverify:all -javaagent:Light.jar=test -cp $cp pzlight.Release21Test
    if($LASTEXITCODE){throw '2.1 offline'}
    & $java -Xverify:all -cp $cp pzlight.EvidenceTest
    if($LASTEXITCODE){throw '2.0.1 offline'}
    & $java -Xverify:all -cp $cp pzlight.Release20Test
    if($LASTEXITCODE){throw '2.0 offline'}
    & $java -Xverify:all -cp $cp pzlight.Release17Test
    if($LASTEXITCODE){throw '1.7 offline'}
    & $java -cp $cp pzlight.Release14Test "$Game" "vp"
    if($LASTEXITCODE){throw '1.4 offline'}
    & $java -cp $cp pzlight.Release13Test
    if($LASTEXITCODE){throw '1.3 native'}
    & $java -cp $cp pzlight.NativeTest
    if($LASTEXITCODE){throw "native"}
    & $java -cp $cp pzlight.LowTest
    if($LASTEXITCODE){throw "low"}
    & $java -cp $cp pzlight.IsoCheck
    if($LASTEXITCODE){throw "iso"}
    & $java -cp $cp pzlight.ScriptCheck "$Game\media\scripts"
    if($LASTEXITCODE){throw "scripts"}
    & $java -cp $cp pzlight.Check4
    if($LASTEXITCODE){throw "physics or mipmap"}
    $raw=& $java -XX:+UseShenandoahGC -Xmx1024m -cp $cp pzlight.DeepTest
    if($LASTEXITCODE){throw "deep reference"}
    $opt=& $java -XX:+UseShenandoahGC -Xmx1024m -javaagent:Light.jar=test -cp $cp pzlight.DeepTest
    if($LASTEXITCODE -or $raw[0] -ne $opt[0]){throw "deep test"}
    $raw
    $opt
    $a=& $java -cp $cp pzlight.EngineTest
    if($LASTEXITCODE){throw "reference test"}
    $b=& $java -javaagent:Light.jar=test -cp $cp pzlight.EngineTest
    if($LASTEXITCODE -or $a[0] -ne $b[0]){throw "engine test"}
    $a
    $b
  }
  foreach($artifact in 'Light.jar','PZKernels.dll','PZLight.exe'){
    Copy-Item -LiteralPath (Join-Path $tmp $artifact) -Destination $root -Force
  }
  if(Test-Path "VulkanDev\PZIsoVk.dll"){
    New-Item -ItemType Directory -Force "$root\VulkanDev" | Out-Null
    Copy-Item -LiteralPath "$tmp\VulkanDev\PZIsoVk.dll" -Destination "$root\VulkanDev\PZIsoVk.dll" -Force
  }
  Write-Output $tmp
}finally{Pop-Location}
