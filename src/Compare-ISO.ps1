# Offline only. No external modules, no save or configuration writes.
param([string[]]$Roots=@((Split-Path $PSScriptRoot)))
$ErrorActionPreference='Stop'
function Convert-IsoTime([string]$Value){
    [datetime]::Parse(($Value -replace '(\.\d{7})\d+$','$1'),[cultureinfo]::InvariantCulture)
}
function Get-IsoMean([object[]]$Rows,[string]$Field,[double]$Count){
    if($Rows.Count -eq 0 -or !$Rows[0].PSObject.Properties[$Field] -or $Count -le 0){return $null}
    $sum=0.0
    foreach($row in $Rows){$sum += [double]$row.$Field}
    [math]::Round($sum/$Count,3)
}
foreach($root in $Roots){
    $file=Join-Path $root 'ISO-30s.csv'
    if(!(Test-Path -LiteralPath $file)){Write-Warning "計測記録なし $root";continue}
    foreach($trial in Import-Csv -LiteralPath $file -Encoding UTF8){
        if($trial.run -notmatch '^[a-f0-9]{32}$' -or $trial.mode -notin 'cpu','baseline'){continue}
        $dir=Join-Path $root ('runs\'+$trial.run)
        $profile=Join-Path $dir ('profile-'+$trial.mode+'.csv')
        $effects=Join-Path $dir 'effects.csv'
        if(!(Test-Path -LiteralPath $profile) -or !(Test-Path -LiteralPath $effects)){Write-Warning "処理別ログなし $dir";continue}
        $end=Convert-IsoTime $trial.time
        $start=$end.AddSeconds(-30)
        $p=@{};$e=@{};$first=$null
        foreach($row in Import-Csv -LiteralPath $effects -Encoding UTF8){
            if($row.phase -eq 'play'){$e[$row.time]=$row}
        }
        $a=@();$b=@()
        foreach($row in Import-Csv -LiteralPath $profile -Encoding UTF8){
            $time=Convert-IsoTime $row.time
            if($time -gt $end){break}
            if($null -ne $first -and $first -ge $start -and $e.ContainsKey($row.time)){
                $a+=$row;$b+=$e[$row.time];$p[$row.time]=$true
            }
            $first=$time
        }
        $updates=Get-IsoMean $a updateCalls 1
        $detail=Join-Path $dir 'detail.csv'
        $d=@()
        if(Test-Path -LiteralPath $detail){$d=@(Import-Csv -LiteralPath $detail -Encoding UTF8 | Where-Object {$p.ContainsKey($_.time)})}
        $calls=Get-IsoMean $b luaCalls 1
        $lua=Get-IsoMean $b luaInclusiveMs $updates
        if($trial.mode -eq 'baseline'){$lua=$null;$calls=$null}
        [pscustomobject]@{
            Version=Split-Path $root -Leaf
            EndTime=$trial.time
            Mode=$trial.mode
            Backend=$trial.backend
            FPS=[double]$trial.displayHz
            Low1FPS=[double]$trial.displayLow1Hz
            MaxMs=[double]$trial.displayMaxMs
            DisplayOverBudget=[int]$trial.displayOverBudget
            UpdateOverBudget=[int]$trial.updateOverBudget
            Windows=$a.Count
            Updates=$updates
            UpdateMs=Get-IsoMean $a updateTotalMs $updates
            WorldMsPerUpdate=Get-IsoMean $a worldUpdateTotalMs $updates
            PhysicsMsPerUpdate=Get-IsoMean $a physicsTotalMs $updates
            RenderMsPerUpdate=Get-IsoMean $a renderTotalMs $updates
            LuaMsPerUpdate=$lua
            LuaCallsPerUpdate=if($calls -and $updates){[math]::Round($calls/$updates,2)}
            QuadsPerUpdate=Get-IsoMean $b ringQuads $updates
            VehicleReadsPerUpdate=Get-IsoMean $d getVehiclesCalls $updates
            PartLookupsPerUpdate=Get-IsoMean $d partLookups $updates
            VehicleSpawnMs=Get-IsoMean $a vehicleSpawnTotalMs 1
            VehicleSpawnCalls=Get-IsoMean $a vehicleSpawnCalls 1
            ParkingZoneMs=Get-IsoMean $a parkingZoneTotalMs 1
            RoadPolylineMs=Get-IsoMean $a roadPolylineTotalMs 1
            TrafficJamMs=Get-IsoMean $a trafficJamTotalMs 1
            VehicleModelMs=Get-IsoMean $a vehicleModelTotalMs 1
            VehiclePlacementCheckMs=Get-IsoMean $a vehiclePlacementCheckTotalMs 1
            VehicleCreatePhysicsMs=Get-IsoMean $a vehicleCreatePhysicsTotalMs 1
            VehicleUpdateMsPerUpdate=Get-IsoMean $a vehicleUpdateTotalMs $updates
            VehiclePostMsPerUpdate=Get-IsoMean $a vehiclePostUpdateTotalMs $updates
            VehiclePartsMsPerUpdate=Get-IsoMean $a vehicleUpdatePartsTotalMs $updates
            SaveTotalMs=Get-IsoMean $a savePartTotalMs 1
            UploadTotalMs=Get-IsoMean $a upload2DTotalMs 1
            VPThreadMismatches=Get-IsoMean $d vpThreadMismatch 1
            DroppedSpikes=Get-IsoMean $d spikesDropped 1
        }
    }
}