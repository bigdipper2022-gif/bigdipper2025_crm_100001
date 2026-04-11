[CmdletBinding()]
param(
    [int]$RefreshMs = 500,
    [switch]$Once,
    [switch]$NoColor
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

# -----------------------------
# User portfolio configuration
# -----------------------------
$Portfolio = @(
    [pscustomobject]@{ Symbol = 'XION'; Quantity = 275; AvgPrice = 261.50; Price = 250.71 },
    [pscustomobject]@{ Symbol = 'BTC';  Quantity = 0.001900; AvgPrice = 108199000; Price = 108227000 }
)

$Account = [pscustomobject]@{
    Principal        = 1210000.0
    CashBalance      = 1000000.0
    PrevRealBalance  = 1212925.0   # previous realized account balance snapshot
}

function Format-KRW {
    param([double]$Value)
    return ('{0:N0}원' -f $Value)
}

function Format-Rate {
    param([double]$Value)
    $prefix = if ($Value -gt 0) { '+' } elseif ($Value -lt 0) { '' } else { '' }
    return ("{0}{1:N2}%" -f $prefix, $Value)
}

function Clamp {
    param([double]$Value, [double]$Min, [double]$Max)
    if ($Value -lt $Min) { return $Min }
    if ($Value -gt $Max) { return $Max }
    return $Value
}

function New-Bar {
    param(
        [double]$Percent,
        [int]$Width = 30,
        [string]$Fill = '█',
        [string]$Empty = '·'
    )
    $p = Clamp $Percent 0 100
    $filled = [Math]::Round(($p / 100.0) * $Width)
    $filled = [int](Clamp $filled 0 $Width)
    return ('[' + ($Fill * $filled) + ($Empty * ($Width - $filled)) + "] {0,6:N2}%" -f $Percent)
}

function New-DeltaBar {
    param(
        [double]$Rate,
        [int]$HalfWidth = 14
    )
    $center = '|'
    $limit = 10.0
    $normalized = Clamp ($Rate / $limit) -1 1
    $blocks = [Math]::Round([Math]::Abs($normalized) * $HalfWidth)
    $blocks = [int](Clamp $blocks 0 $HalfWidth)

    $left = '·' * $HalfWidth
    $right = '·' * $HalfWidth

    if ($Rate -lt 0) {
        $left = ('░' * $blocks).PadLeft($HalfWidth, '·')
    }
    elseif ($Rate -gt 0) {
        $right = ('░' * $blocks).PadRight($HalfWidth, '·')
    }

    return "[$left$center$right] " + (Format-Rate $Rate)
}

function Build-DashboardLines {
    param(
        [array]$Positions,
        [pscustomobject]$AccountState,
        [datetime]$Now
    )

    $rows = @()

    $evalTotal = 0.0
    $pnlTotal = 0.0
    $invested = 0.0

    $positionRows = foreach ($p in $Positions) {
        $eval = [double]$p.Quantity * [double]$p.Price
        $cost = [double]$p.Quantity * [double]$p.AvgPrice
        $pnl = $eval - $cost
        $rate = if ($cost -eq 0) { 0.0 } else { ($pnl / $cost) * 100.0 }

        $evalTotal += $eval
        $pnlTotal += $pnl
        $invested += $cost

        [pscustomobject]@{
            Symbol = $p.Symbol
            Quantity = $p.Quantity
            AvgPrice = $p.AvgPrice
            Price = $p.Price
            Eval = $eval
            Cost = $cost
            Pnl = $pnl
            Rate = $rate
            AllocationPct = 0.0
        }
    }

    if ($evalTotal -gt 0) {
        foreach ($pr in $positionRows) {
            $pr.AllocationPct = ($pr.Eval / $evalTotal) * 100.0
        }
    }

    $cash = [double]$AccountState.CashBalance
    $principal = [double]$AccountState.Principal
    $totalAssets = $cash + $evalTotal
    $totalReturn = $totalAssets - $principal
    $totalReturnRate = if ($principal -eq 0) { 0.0 } else { ($totalReturn / $principal) * 100.0 }

    $realBalance = $principal + $pnlTotal
    $balanceDelta = $realBalance - [double]$AccountState.PrevRealBalance
    $balanceDeltaRate = if ([double]$AccountState.PrevRealBalance -eq 0) { 0.0 } else { ($balanceDelta / [double]$AccountState.PrevRealBalance) * 100.0 }

    $cashWeight = if ($totalAssets -eq 0) { 0.0 } else { ($cash / $totalAssets) * 100.0 }
    $coinWeight = if ($totalAssets -eq 0) { 0.0 } else { ($evalTotal / $totalAssets) * 100.0 }

    $rows += '┌──────────────────────────────────────────────────────────────────────────────────────────────┐'
    $rows += '│  투자 대시보드 (Anti-Flicker Render / Cursor Repaint)                                      │'
    $rows += '├──────────────────────────────────────────────────────────────────────────────────────────────┤'
    $rows += ('│ 갱신시각: {0,-24}   모드: PAPER                                                        │' -f $Now.ToString('yyyy-MM-dd HH:mm:ss'))
    $rows += ('│ 투자원금: {0,-18} 현재계좌잔고: {1,-20} 총수익률: {2,-11}                 │' -f (Format-KRW $principal), (Format-KRW $totalAssets), (Format-Rate $totalReturnRate))
    $rows += ('│ 총손익:   {0,-18} 코인평가액:   {1,-20} 현금잔고:  {2,-14}                 │' -f (Format-KRW $totalReturn), (Format-KRW $evalTotal), (Format-KRW $cash))
    $rows += '├──────────────────────────────────────────────────────────────────────────────────────────────┤'
    $rows += ('│ 자산 배분  현금 {0,6:N2}% / 투자 {1,6:N2}%                                                    │' -f $cashWeight, $coinWeight)
    $rows += ('│ {0,-92} │' -f (New-Bar -Percent $coinWeight -Width 62))
    $rows += ('│ 실시간 계좌잔고 변동 (vs 이전 스냅샷): {0,-47} │' -f (New-DeltaBar -Rate $balanceDeltaRate -HalfWidth 20))
    $rows += ('│ 변동금액: {0,-20} 이전잔고: {1,-20}                                         │' -f (Format-KRW $balanceDelta), (Format-KRW $AccountState.PrevRealBalance))
    $rows += '├──────────────────────────────────────────────────────────────────────────────────────────────┤'
    $rows += '│ 종목별 현황                                                                                │'
    $rows += '│ 심볼    수량           평균매수         현재가           평가금액           손익      수익률  │'
    $rows += '├──────────────────────────────────────────────────────────────────────────────────────────────┤'

    foreach ($pr in $positionRows) {
        $rows += ('│ {0,-6} {1,12:N6} {2,14:N0}원 {3,14:N0}원 {4,14:N0}원 {5,12:N0}원 {6,8:N2}% │' -f
            $pr.Symbol, $pr.Quantity, $pr.AvgPrice, $pr.Price, $pr.Eval, $pr.Pnl, $pr.Rate)
        $rows += ('│      비중 {0,6:N2}%  {1,-75} │' -f $pr.AllocationPct, (New-Bar -Percent $pr.AllocationPct -Width 40))
    }

    $rows += '├──────────────────────────────────────────────────────────────────────────────────────────────┤'
    $rows += '│ 안내: 깜박임 제거를 위해 전체 Clear-Host를 사용하지 않고 커서 재도색 방식으로 렌더링합니다. │'
    $rows += '└──────────────────────────────────────────────────────────────────────────────────────────────┘'

    return ,$rows
}

function Write-Dashboard {
    param([string[]]$Lines)

    if (-not $script:initialized) {
        [Console]::CursorVisible = $false
        [Console]::Clear()
        $script:initialized = $true
    }

    [Console]::SetCursorPosition(0, 0)
    $width = [Console]::WindowWidth

    for ($i = 0; $i -lt $Lines.Count; $i++) {
        $text = $Lines[$i]
        if ($text.Length -gt ($width - 1)) {
            $text = $text.Substring(0, [Math]::Max(0, $width - 1))
        }

        if ($NoColor) {
            [Console]::Write($text.PadRight([Math]::Max(0, $width - 1)))
        }
        else {
            $fg = if ($text -match '총손익:\s+-') { 'Red' }
                  elseif ($text -match '총손익:\s+\+') { 'Green' }
                  elseif ($text -match '수익률:\s+-') { 'Red' }
                  elseif ($text -match '수익률:\s+\+') { 'Green' }
                  else { 'Gray' }
            Write-Host ($text.PadRight([Math]::Max(0, $width - 1))) -ForegroundColor $fg -NoNewline
        }

        if ($i -lt $Lines.Count - 1) {
            [Console]::Write("`n")
        }
    }

    # Clear tail area when previous frame was longer
    $current = $Lines.Count
    $previous = if ($null -eq $script:lastLineCount) { 0 } else { [int]$script:lastLineCount }
    if ($previous -gt $current) {
        for ($j = $current; $j -lt $previous; $j++) {
            [Console]::SetCursorPosition(0, $j)
            [Console]::Write((' ' * [Math]::Max(0, $width - 1)))
        }
    }

    $script:lastLineCount = $current
}

try {
    do {
        $lines = Build-DashboardLines -Positions $Portfolio -AccountState $Account -Now (Get-Date)
        Write-Dashboard -Lines $lines

        if (-not $Once) {
            Start-Sleep -Milliseconds $RefreshMs
        }
    } while (-not $Once)
}
finally {
    [Console]::CursorVisible = $true
    [Console]::SetCursorPosition(0, [Math]::Min([Console]::BufferHeight - 1, ($script:lastLineCount + 1)))
}
