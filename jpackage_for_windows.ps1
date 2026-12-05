#-----------------------------------------------------------------------
#  BuildAndPackage.ps1
#
#  1. Builds the fat JAR with Gradle (shadowJar)
#  2. Creates an MSI installer with jpackage
#
#  Run it IN THE GIT BASH shell (MINGw64) so as to get the right paths for java:
#      powershell -ExecutionPolicy Bypass -File jpackage_for_windows.ps1
#-----------------------------------------------------------------------

# -------------------------------------------------------
# Fail on the first error – makes debugging easier
# -------------------------------------------------------
$ErrorActionPreference = 'Stop'          # stop on any error

# -------------------------------------------------------
# CONFIG – tweak these values to match your project
# -------------------------------------------------------
$ProjectRoot      = Split-Path -Parent $MyInvocation.MyCommand.Path   # the folder that contains this script
$BuildDir         = Join-Path $ProjectRoot 'build'
$LibsDir          = Join-Path $BuildDir 'libs'                         # Gradle puts the JARs here
$OutputDir        = Join-Path $BuildDir 'jpackage'                     # jpackage writes there

# App metadata
$AppName         = 'Klikr'
$AppVersion      = '1.0.1'
$Vendor          = 'Klikr'
$Description     = 'Klikr JavaFX application'

# Main‑class – adjust if your launcher class lives elsewhere
$MainClass       = 'klikr.Klikr_application'     # fully‑qualified class name

# The JAR that `shadowJar` produces
$JarName         = 'klikr.jar'          # (adjust if the artifact has a different name)

# -------------------------------------------------------
# JDK selection – same behaviour as select_jdk.sh:
# lists ONLY the installed JDKs that have JavaFX bundled (and jpackage),
# the user picks one. JDKs without bundled JavaFX are not listed.
#
#   Searched: SDKMAN (Git Bash), $env:JAVA_HOME, Program Files\{Java, Eclipse
#             Adoptium, Zulu, BellSoft, Microsoft, Amazon Corretto, Semeru},
#             %USERPROFILE%\.jdks (IntelliJ)
#   Override: $env:KLIKR_JAVA_HOME = 'C:\path\to\jdk'   (no question asked)
#   Default (Enter / non-interactive): the JDK in $env:JAVA_HOME, else the first.
#   Get one:  sdk install java 27.0.0-fx+35-zulu   (or download a Zulu "FX" JDK)
# -------------------------------------------------------
function Test-FxJdk([string]$Home_) {
    (Test-Path -LiteralPath (Join-Path $Home_ 'bin\jpackage.exe')) -and
    (Test-Path -LiteralPath (Join-Path $Home_ 'jmods\javafx.base.jmod'))
}

function Resolve-Real([string]$Path) {
    try {
        $item = Get-Item -LiteralPath $Path -ErrorAction Stop
        $target = $null
        if ($item.PSObject.Properties.Name -contains 'ResolvedTarget' -and $item.ResolvedTarget) { $target = $item.ResolvedTarget }
        elseif ($item.LinkType) { $target = @($item.Target)[0] }
        if ($target) { return [IO.Path]::GetFullPath($target).TrimEnd('\') }
        return $item.FullName.TrimEnd('\')
    } catch { return $null }
}

function Get-JdkLabel([string]$Home_) {
    $rel = Join-Path $Home_ 'release'
    if (-not (Test-Path -LiteralPath $rel)) { return '?' }
    $txt = Get-Content -LiteralPath $rel -Raw
    $v = if ($txt -match 'JAVA_VERSION="([^"]*)"') { $Matches[1] } else { '?' }
    $i = if ($txt -match 'IMPLEMENTOR="([^"]*)"')  { $Matches[1] } else { '' }
    "$v $i".Trim()
}

function Select-Jdk {
    $found = New-Object System.Collections.Generic.List[string]
    function Add-Jdk([string]$p) {
        if (-not $p -or -not (Test-Path -LiteralPath $p -PathType Container)) { return }
        $real = Resolve-Real $p
        if (-not $real -or -not (Test-FxJdk $real)) { return }
        if (-not ($found | Where-Object { $_ -ieq $real })) { $found.Add($real) }
    }

    # explicit override
    if ($env:KLIKR_JAVA_HOME) {
        $real = Resolve-Real $env:KLIKR_JAVA_HOME
        if (-not $real -or -not (Test-FxJdk $real)) {
            throw "KLIKR_JAVA_HOME='$($env:KLIKR_JAVA_HOME)' is not a JDK with jpackage and bundled JavaFX."
        }
        $chosen = $real
    } else {
        # gather JavaFX-bundled JDKs
        $sdk = Join-Path $env:USERPROFILE '.sdkman\candidates\java'
        if (Test-Path $sdk) {
            Get-ChildItem -LiteralPath $sdk -Directory | Where-Object Name -ne 'current' | ForEach-Object { Add-Jdk $_.FullName }
        }
        foreach ($vendor in 'Java','Eclipse Adoptium','Zulu','BellSoft','Microsoft','Amazon Corretto','Semeru') {
            $dir = Join-Path $env:ProgramFiles $vendor
            if (Test-Path $dir) { Get-ChildItem -LiteralPath $dir -Directory | ForEach-Object { Add-Jdk $_.FullName } }
        }
        $ij = Join-Path $env:USERPROFILE '.jdks'
        if (Test-Path $ij) { Get-ChildItem -LiteralPath $ij -Directory | ForEach-Object { Add-Jdk $_.FullName } }
        if ($env:JAVA_HOME) { Add-Jdk $env:JAVA_HOME }

        if ($found.Count -eq 0) {
            throw "No installed JDK with bundled JavaFX (and jpackage) was found. Install one, e.g. a Zulu 'FX' JDK or: sdk install java 27.0.0-fx+35-zulu"
        }

        # default: $env:JAVA_HOME if listed, else the first
        $defaultIdx = 0
        if ($env:JAVA_HOME) {
            $jh = Resolve-Real $env:JAVA_HOME
            for ($k = 0; $k -lt $found.Count; $k++) { if ($jh -and $found[$k] -ieq $jh) { $defaultIdx = $k } }
        }

        if ([Console]::IsInputRedirected) {
            $chosen = $found[$defaultIdx]                       # non interactive
        } else {
            Write-Host 'JDKs with bundled JavaFX found on this machine:'
            for ($k = 0; $k -lt $found.Count; $k++) {
                $mark = if ($k -eq $defaultIdx) { '  (default)' } else { '' }
                Write-Host ("  {0}) {1}" -f ($k + 1), $found[$k])
                Write-Host ("       {0}{1}" -f (Get-JdkLabel $found[$k]), $mark)
            }
            $ans = Read-Host "Select [1-$($found.Count)] (Enter = $($defaultIdx + 1))"
            if ([string]::IsNullOrWhiteSpace($ans)) { $chosen = $found[$defaultIdx] }
            elseif ($ans -match '^\d+$' -and [int]$ans -ge 1 -and [int]$ans -le $found.Count) { $chosen = $found[[int]$ans - 1] }
            else { throw "Invalid selection '$ans'" }
        }
    }

    $env:JAVA_HOME = $chosen
    $env:Path      = "$chosen\bin;$env:Path"
    Write-Host "Using JDK  : $chosen"
    Write-Host "             $(Get-JdkLabel $chosen)"
    return $chosen
}

$JavaHome        = Select-Jdk

# JavaFX comes bundled in the JDK's jmods
$JavaModules     = "$JavaHome\jmods"

# Modules that your app needs (comma‑separated, no spaces)
$AddModules      = @(
    'javafx.base',
    'javafx.graphics',
    'javafx.controls',
    'javafx.fxml',
    'javafx.media',
    'javafx.web',
    'java.base','java.compiler','java.desktop','java.instrument','java.management',
    'java.naming','java.net.http','java.scripting','java.security.jgss','java.sql',
    'jdk.httpserver','jdk.jfr','jdk.jsobject','jdk.unsupported','jdk.xml.dom'
)

# Windows icon – must be a .ico file
$IconPath        = Join-Path $ProjectRoot 'src\main\resources\icons\klikr.ico'  # <-- provide your own

# Java options you want inside the installer
$JavaOptions     = '-Xmx8g'            # example; change if you need more memory

# -------------------------------------------------------
# Build the fat JAR (Gradle)
# -------------------------------------------------------
Write-Host " Building the fat JAR with Gradle ..."
& "$ProjectRoot\gradlew.bat" shadowJar   # the Gradle wrapper will do everything

# -------------------------------------------------------
# Run jpackage – create the MSI
# -------------------------------------------------------
Write-Host " Packaging with jpackage ..."

$jpackageArgs = @(
    '--type', 'msi',
    '--name',      $AppName,
    '--app-version', $AppVersion,
    '--vendor',    $Vendor,
    '--description', $Description,
    '--input',     $LibsDir,
    '--main-jar',  $JarName,
    '--main-class', $MainClass,
    '--module-path', $JavaModules,
    '--add-modules', ($AddModules -join ','),
    '--icon',      $IconPath,
    '--java-options', $JavaOptions,
    '--dest',       $OutputDir,
    '--resource-dir', 'src/main/resources/scripts'
)

# Show the exact command for debugging
$cmd = "$env:JAVA_HOME\bin\jpackage.exe " + ($jpackageArgs -join ' ')

Write-Host "`n$cmd`n"

# Execute it
& "$env:JAVA_HOME\bin\jpackage.exe" @jpackageArgs

Write-Host "`MSI created in $OutputDir`n"