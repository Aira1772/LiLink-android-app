#requires -Version 5.1
<#
    Shared uiautomator helpers for probe.ps1 / flow.ps1.

    All three functions read the XML produced by `uiautomator dump`, so they work on any Android
    version we support (API 23+) without extra tooling.
#>

function Get-VisibleText {
    param([string]$Path)
    if (-not (Test-Path $Path)) { return @() }
    $doc = Get-Content $Path -Raw -Encoding UTF8
    [regex]::Matches($doc, "text=['`"]([^'`"]+)['`"]") | ForEach-Object { $_.Groups[1].Value }
}

function Get-NodeBoundsCenter {
    param([string]$Node)
    $bounds = [regex]::Match($Node, "bounds=['`"]\[(\d+),(\d+)\]\[(\d+),(\d+)\]['`"]")
    if (-not $bounds.Success) { return $null }
    return @(
        [int](([int]$bounds.Groups[1].Value + [int]$bounds.Groups[3].Value) / 2),
        [int](([int]$bounds.Groups[2].Value + [int]$bounds.Groups[4].Value) / 2)
    )
}

function Find-NodeCenter {
    param([string]$Path, [string]$Text)
    if (-not (Test-Path $Path)) { return $null }
    $doc = Get-Content $Path -Raw -Encoding UTF8
    $escaped = [regex]::Escape($Text)
    $node = [regex]::Match($doc, "<node[^>]*text=['`"]$escaped['`"][^>]*>")
    if (-not $node.Success) { return $null }
    return Get-NodeBoundsCenter -Node $node.Value
}

function Find-NodeCenterById {
    param([string]$Path, [string]$Id)
    if (-not (Test-Path $Path)) { return $null }
    $doc = Get-Content $Path -Raw -Encoding UTF8
    $escaped = [regex]::Escape($Id)
    # Compose exposes semantics testTag values as resource-id once testTagsAsResourceId is on.
    $node = [regex]::Match($doc, "<node[^>]*resource-id=['`"][^'`"]*$escaped['`"][^>]*>")
    if (-not $node.Success) { return $null }
    return Get-NodeBoundsCenter -Node $node.Value
}
