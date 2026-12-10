[CmdletBinding()]
param(
    [switch]$Check
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$jsonPath = Join-Path $root 'shared\design-tokens.json'
$swiftPath = Join-Path $root 'ios\SUESCampus\Shared\GeneratedDesignTokens.swift'
$kotlinPath = Join-Path $root 'app\src\main\java\com\sues\campusassistant\ui\theme\GeneratedDesignTokens.kt'

if (-not (Test-Path -LiteralPath $jsonPath)) {
    throw "design token source not found: $jsonPath"
}

$tokens = Get-Content -LiteralPath $jsonPath -Raw -Encoding UTF8 | ConvertFrom-Json
$invariant = [System.Globalization.CultureInfo]::InvariantCulture
$header = '// AUTO-GENERATED from shared/design-tokens.json. Do not edit by hand.'
$header2 = '// Change the value in the JSON, then run tools/generate-design-tokens.ps1 (Android is the baseline).'

function Fmt([double]$value) {
    return [string]::Format($invariant, '{0:0.####}', $value)
}

function Get-OrderedKeys($object) {
    return @($object.PSObject.Properties | ForEach-Object { $_.Name })
}

function Get-Value($object, [string]$key) {
    return $object.PSObject.Properties[$key].Value
}

function To-KotlinName([string]$name) {
    if ($name.Length -eq 0) { return $name }
    return $name.Substring(0, 1).ToUpperInvariant() + $name.Substring(1)
}

function Get-Swift {
    $lines = New-Object System.Collections.Generic.List[string]
    $lines.Add($header)
    $lines.Add($header2)
    $lines.Add('')
    $lines.Add('import SwiftUI')
    $lines.Add('')
    $lines.Add('enum GeneratedDesignTokens {')

    $lines.Add('    enum Space {')
    foreach ($key in Get-OrderedKeys $tokens.space) {
        $lines.Add("        static let $key`: CGFloat = $(Fmt (Get-Value $tokens.space $key))")
    }
    $lines.Add('')
    $lines.Add('        static func pagePadding(width: CGFloat) -> CGFloat {')
    $lines.Add("            if width >= $(Fmt $tokens.space.pagePaddingWideThreshold) { return $(Fmt $tokens.space.pagePaddingWide) }")
    $lines.Add("            if width >= $(Fmt $tokens.space.pagePaddingMediumThreshold) { return $(Fmt $tokens.space.pagePaddingMedium) }")
    $lines.Add("            return $(Fmt $tokens.space.pagePaddingCompact)")
    $lines.Add('        }')
    $lines.Add('    }')

    $lines.Add('    enum Radius {')
    foreach ($key in Get-OrderedKeys $tokens.radius) {
        $lines.Add("        static let $key`: CGFloat = $(Fmt (Get-Value $tokens.radius $key))")
    }
    $lines.Add('    }')

    $lines.Add('    enum Typography {')
    foreach ($key in Get-OrderedKeys $tokens.typography) {
        $lines.Add("        static let $key`: CGFloat = $(Fmt (Get-Value $tokens.typography $key))")
    }
    $lines.Add('    }')

    $lines.Add('    enum Elevation {')
    $lines.Add('        struct Level {')
    $lines.Add('            let ambient: Double')
    $lines.Add('            let key: Double')
    $lines.Add('            let blur: CGFloat')
    $lines.Add('            let y: CGFloat')
    $lines.Add('        }')
    $lines.Add('')
    foreach ($key in Get-OrderedKeys $tokens.elevation) {
        $level = Get-Value $tokens.elevation $key
        $lines.Add("        static let $key = Level(ambient: $(Fmt $level.ambient), key: $(Fmt $level.key), blur: $(Fmt $level.blur), y: $(Fmt $level.y))")
    }
    $lines.Add('    }')

    $lines.Add('    enum Opacity {')
    foreach ($key in Get-OrderedKeys $tokens.opacity) {
        $lines.Add("        static let $key`: Double = $(Fmt (Get-Value $tokens.opacity $key))")
    }
    $lines.Add('    }')

    $lines.Add('    enum Motion {')
    foreach ($key in Get-OrderedKeys $tokens.motion) {
        $lines.Add("        static let $key`: TimeInterval = $(Fmt (Get-Value $tokens.motion $key))")
    }
    $lines.Add('    }')

    $lines.Add('    enum Touch {')
    foreach ($key in Get-OrderedKeys $tokens.touch) {
        $lines.Add("        static let $key`: CGFloat = $(Fmt (Get-Value $tokens.touch $key))")
    }
    $lines.Add('    }')

    $layout = $tokens.layout
    $lines.Add('    enum Layout {')
    foreach ($key in Get-OrderedKeys $layout) {
        $lines.Add("        static let $key`: CGFloat = $(Fmt (Get-Value $layout $key))")
    }
    $lines.Add('')
    $lines.Add('        static func sidebarWidth(screenWidth: CGFloat) -> CGFloat {')
    $lines.Add("            if screenWidth < $(Fmt $layout.sidebarWidthNarrowMax) { return $(Fmt $layout.sidebarWidthNarrow) }")
    $lines.Add("            if screenWidth < $(Fmt $layout.sidebarWidthCompactMax) { return $(Fmt $layout.sidebarWidthCompact) }")
    $lines.Add("            if screenWidth < $(Fmt $layout.sidebarWidthMediumMax) { return $(Fmt $layout.sidebarWidthMedium) }")
    $lines.Add("            return $(Fmt $layout.sidebarWidthWide)")
    $lines.Add('        }')
    $lines.Add('')
    $lines.Add('        static func homeColumns(contentWidth: CGFloat) -> Int {')
    $lines.Add("            if contentWidth >= $(Fmt $layout.gridBreakpoint4) { return 4 }")
    $lines.Add("            if contentWidth >= $(Fmt $layout.gridBreakpoint3) { return 3 }")
    $lines.Add('            return 2')
    $lines.Add('        }')
    $lines.Add('    }')

    $widget = $tokens.widget
    $lines.Add('    enum Widget {')
    foreach ($key in Get-OrderedKeys $widget) {
        $lines.Add("        static let $key`: CGFloat = $(Fmt (Get-Value $widget $key))")
    }
    $lines.Add('    }')
    $lines.Add('}')
    $lines.Add('')
    return ($lines -join "`r`n")
}

function Get-Kotlin {
    $lines = New-Object System.Collections.Generic.List[string]
    $lines.Add('package com.sues.campusassistant.ui.theme')
    $lines.Add('')
    $lines.Add($header)
    $lines.Add($header2)
    $lines.Add('')
    $lines.Add('import androidx.compose.ui.unit.dp')
    $lines.Add('import androidx.compose.ui.unit.sp')
    $lines.Add('')
    $lines.Add('object GeneratedDesignTokens {')

    $lines.Add('    object Space {')
    foreach ($key in Get-OrderedKeys $tokens.space) {
        if ($key -like '*Threshold*' -or $key -like '*Padding*') {
            $lines.Add("        const val $(To-KotlinName $key) = $(Fmt (Get-Value $tokens.space $key))")
        } else {
            $lines.Add("        val $(To-KotlinName $key) = $(Fmt (Get-Value $tokens.space $key)).dp")
        }
    }
    $lines.Add('')
    $lines.Add('        fun pagePadding(widthDp: Float): Float = when {')
    $lines.Add("            widthDp >= $(Fmt $tokens.space.pagePaddingWideThreshold) -> $(Fmt $tokens.space.pagePaddingWide)f")
    $lines.Add("            widthDp >= $(Fmt $tokens.space.pagePaddingMediumThreshold) -> $(Fmt $tokens.space.pagePaddingMedium)f")
    $lines.Add("            else -> $(Fmt $tokens.space.pagePaddingCompact)f")
    $lines.Add('        }')
    $lines.Add('    }')

    $lines.Add('    object Radius {')
    foreach ($key in Get-OrderedKeys $tokens.radius) {
        $lines.Add("        val $(To-KotlinName $key) = $(Fmt (Get-Value $tokens.radius $key)).dp")
    }
    $lines.Add('    }')

    $lines.Add('    object Typography {')
    foreach ($key in Get-OrderedKeys $tokens.typography) {
        $lines.Add("        val $(To-KotlinName $key) = $(Fmt (Get-Value $tokens.typography $key)).sp")
    }
    $lines.Add('    }')

    $lines.Add('    object Elevation {')
    $lines.Add('        data class Level(')
    $lines.Add('            val ambientAlpha: Float,')
    $lines.Add('            val keyAlpha: Float,')
    $lines.Add('            val blur: androidx.compose.ui.unit.Dp,')
    $lines.Add('        )')
    $lines.Add('')
    foreach ($key in Get-OrderedKeys $tokens.elevation) {
        $level = Get-Value $tokens.elevation $key
        $lines.Add("        val $(To-KotlinName $key) = Level($(Fmt $level.ambient)f, $(Fmt $level.key)f, $(Fmt $level.blur).dp)")
    }
    $lines.Add('    }')

    $lines.Add('    object Opacity {')
    foreach ($key in Get-OrderedKeys $tokens.opacity) {
        $lines.Add("        const val $(To-KotlinName $key) = $(Fmt (Get-Value $tokens.opacity $key))f")
    }
    $lines.Add('    }')

    $lines.Add('    object Touch {')
    foreach ($key in Get-OrderedKeys $tokens.touch) {
        $lines.Add("        val $(To-KotlinName $key) = $(Fmt (Get-Value $tokens.touch $key)).dp")
    }
    $lines.Add('    }')

    $layout = $tokens.layout
    $lines.Add('    object Layout {')
    foreach ($key in Get-OrderedKeys $layout) {
        $lines.Add("        const val $(To-KotlinName $key) = $(Fmt (Get-Value $layout $key))")
    }
    $lines.Add('')
    $lines.Add('        fun sidebarWidth(screenWidthDp: Int): Int = when {')
    $lines.Add("            screenWidthDp < $(Fmt $layout.sidebarWidthNarrowMax) -> $(Fmt $layout.sidebarWidthNarrow)")
    $lines.Add("            screenWidthDp < $(Fmt $layout.sidebarWidthCompactMax) -> $(Fmt $layout.sidebarWidthCompact)")
    $lines.Add("            screenWidthDp < $(Fmt $layout.sidebarWidthMediumMax) -> $(Fmt $layout.sidebarWidthMedium)")
    $lines.Add("            else -> $(Fmt $layout.sidebarWidthWide)")
    $lines.Add('        }')
    $lines.Add('')
    $lines.Add('        fun homeColumns(contentWidthDp: Float): Int = when {')
    $lines.Add("            contentWidthDp >= $(Fmt $layout.gridBreakpoint4) -> 4")
    $lines.Add("            contentWidthDp >= $(Fmt $layout.gridBreakpoint3) -> 3")
    $lines.Add('            else -> 2')
    $lines.Add('        }')
    $lines.Add('    }')

    $widget = $tokens.widget
    $lines.Add('    object Widget {')
    foreach ($key in Get-OrderedKeys $widget) {
        $lines.Add("        val $(To-KotlinName $key) = $(Fmt (Get-Value $widget $key)).dp")
    }
    $lines.Add('    }')
    $lines.Add('}')
    $lines.Add('')
    return ($lines -join "`r`n")
}

$swift = Get-Swift
$kotlin = Get-Kotlin
$utf8 = New-Object System.Text.UTF8Encoding($false)

if ($Check) {
    $failures = New-Object System.Collections.Generic.List[string]
    $pairs = @(
        @{ Path = $swiftPath; Content = $swift },
        @{ Path = $kotlinPath; Content = $kotlin }
    )
    foreach ($pair in $pairs) {
        $existing = if (Test-Path -LiteralPath $pair.Path) { Get-Content -LiteralPath $pair.Path -Raw -Encoding UTF8 } else { '' }
        $normalized = ($pair.Content -replace "`r`n", "`n").TrimEnd()
        $current = if ($null -eq $existing) { '' } else { ($existing -replace "`r`n", "`n").TrimEnd() }
        if ($current -ne $normalized) {
            $failures.Add($pair.Path)
        }
    }
    if ($failures.Count -gt 0) {
        Write-Output ('design tokens out of date: ' + ($failures -join ', '))
        exit 1
    }
    Write-Output 'design tokens: OK'
    exit 0
}

[System.IO.File]::WriteAllText($swiftPath, $swift, $utf8)
[System.IO.File]::WriteAllText($kotlinPath, $kotlin, $utf8)
Write-Output "generated: $swiftPath"
Write-Output "generated: $kotlinPath"
