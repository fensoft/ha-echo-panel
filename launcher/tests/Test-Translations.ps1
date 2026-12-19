# Validate translated resources, format placeholders and Java references.
$ErrorActionPreference = 'Stop'
$launcher = Split-Path $PSScriptRoot -Parent

function Read-Strings($path) {
    [xml]$document = Get-Content -LiteralPath $path -Raw -Encoding UTF8
    $result = @{}
    foreach ($node in $document.resources.string) {
        $key = $node.GetAttribute('name')
        if ($result.ContainsKey($key)) {
            throw "Duplicate resource: $key"
        }
        if ([string]::IsNullOrWhiteSpace($node.InnerText)) {
            throw "Empty translation: $key"
        }
        $result[$key] = $node.InnerText
    }
    return $result
}

$englishStrings = Read-Strings (Join-Path $launcher 'res/values/strings.xml')
$frenchStrings = Read-Strings (Join-Path $launcher 'res/values-fr/strings.xml')
if (Compare-Object @($englishStrings.Keys) @($frenchStrings.Keys)) {
    throw 'English/French resource keys differ'
}

# Both languages must use the same format arguments in the same order.
foreach ($key in $englishStrings.Keys) {
    $pattern = '%(?:\d+\$)?(?:\.\d+)?[sdf]'
    $englishPlaceholders = @([regex]::Matches($englishStrings[$key], $pattern) | ForEach-Object Value)
    $frenchPlaceholders = @([regex]::Matches($frenchStrings[$key], $pattern) | ForEach-Object Value)
    if (($englishPlaceholders -join '|') -ne ($frenchPlaceholders -join '|')) {
        throw "Format placeholder mismatch: $key"
    }
}

# Every application string reference must exist in the resource tables.
foreach ($file in Get-ChildItem (Join-Path $launcher 'src') -Recurse -Filter *.java) {
    $source = Get-Content -LiteralPath $file.FullName -Raw -Encoding UTF8
    foreach ($match in [regex]::Matches($source, '(?<!android\.)R\.string\.(\w+)')) {
        if (!$englishStrings.ContainsKey($match.Groups[1].Value)) {
            throw "Missing resource in $($file.Name): $match"
        }
    }
}
Write-Output "PASS: $($englishStrings.Count) English/French resources, format placeholders and Java references"
