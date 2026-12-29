param([Parameter(Mandatory=$true)][string]$PaperApiJar,[Parameter(Mandatory=$true)][string]$LibrariesDirectory,[string]$ResidenceJar="D:/MC/Minecraft/Server_Folia/plugins/Residence6.0.2.3.jar")
$ErrorActionPreference='Stop'
$jdk='C:/Program Files/Microsoft/jdk-25.0.3.9-hotspot/bin'
$out=Join-Path $PSScriptRoot 'build/classes'
New-Item -ItemType Directory -Force $out | Out-Null
$classpath=(@($PaperApiJar,$ResidenceJar)+@(Get-ChildItem -LiteralPath $LibrariesDirectory -Recurse -Filter '*.jar' | ForEach-Object FullName)) -join ';'
$sources=@(Get-ChildItem (Join-Path $PSScriptRoot 'src/main/java') -Recurse -Filter '*.java')+@(Get-ChildItem (Join-Path $PSScriptRoot 'tests') -Filter '*.java')
$argsFile=Join-Path $PSScriptRoot 'build/javac.args'
$compilerArgs=@('--release','21','-proc:none','-encoding','UTF-8','-cp',('"'+$classpath.Replace('\','/')+'"'),'-d',('"'+$out.Replace('\','/')+'"'))+@($sources | ForEach-Object { '"'+$_.FullName.Replace('\','/')+'"' })
[IO.File]::WriteAllLines($argsFile,$compilerArgs,[Text.UTF8Encoding]::new($false))
& "$jdk/javac.exe" "@$argsFile"
if($LASTEXITCODE -ne 0){throw 'Compile failed'}
& "$jdk/java.exe" -cp $out online.beanish.bhop.MomentumTest
if($LASTEXITCODE -ne 0){throw 'Tests failed'}
Remove-Item -LiteralPath (Join-Path $out 'online/beanish/bhop/MomentumTest.class')
Copy-Item (Join-Path $PSScriptRoot 'src/main/resources/*') $out
Copy-Item (Join-Path $PSScriptRoot 'LICENSE') $out
& "$jdk/jar.exe" "-J-Djava.io.tmpdir=$PSScriptRoot/build" --create --file (Join-Path $PSScriptRoot 'BHop-1.0.17.jar') -C $out .
if($LASTEXITCODE -ne 0){throw 'JAR packaging failed'}
