# Locates a JDK (21+) and returns its folder.
function Test-JdkFolder([string]$dir) {
    if ([string]::IsNullOrWhiteSpace($dir)) { return $false }
    return (Test-Path (Join-Path $dir "bin\javac.exe")) -and (Test-Path (Join-Path $dir "jmods"))
}

function Find-Jdk {
    if ($env:JAVA_HOME -and (Test-JdkFolder $env:JAVA_HOME)) {
        return (Resolve-Path $env:JAVA_HOME).Path
    }

    foreach ($root in @("C:\Program Files\Java", "C:\Program Files\Eclipse Adoptium",
                        "C:\Program Files\Microsoft", "C:\Program Files\Amazon Corretto")) {
        if (-not (Test-Path $root)) { continue }
        $candidates = Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending
        foreach ($candidate in $candidates) {
            if (Test-JdkFolder $candidate.FullName) { return $candidate.FullName }
        }
    }

    $cmd = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($cmd) {
        $path = $cmd.Source
        try {
            $item = Get-Item $path
            if ($item.Target) { $path = @($item.Target)[0] }
        } catch { }
        $dir = Split-Path -Parent (Split-Path -Parent $path)
        if (Test-JdkFolder $dir) { return $dir }
    }

    throw "JDK 21 or newer was not found. Install a JDK or set JAVA_HOME."
}
