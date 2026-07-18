param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$Username = "admin",
    [string]$Password = "123456"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
$BaseUrl = $BaseUrl.TrimEnd("/")

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [object]$Body = $null
    )
    $request = @{
        Uri = "$BaseUrl$Path"
        Method = $Method
        Headers = $script:Headers
        TimeoutSec = 30
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 12 -Compress
        $request.ContentType = "application/json; charset=utf-8"
        $request.Body = [Text.Encoding]::UTF8.GetBytes($json)
    }
    $response = Invoke-RestMethod @request
    if ($null -eq $response -or $response.code -ne 200) {
        throw "API failed: $Method $Path, code=$($response.code), message=$($response.message)"
    }
    return $response.data
}

function Assert-True {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) {
        throw $Message
    }
}

function Assert-ApiFailure {
    param([string]$Method, [string]$Path)
    try {
        Invoke-Api -Method $Method -Path $Path | Out-Null
    } catch {
        return
    }
    throw "Expected API failure but request succeeded: $Method $Path"
}

$loginJson = @{ username = $Username; password = $Password } | ConvertTo-Json -Compress
$login = Invoke-RestMethod `
    -Uri "$BaseUrl/api/auth/login" `
    -Method Post `
    -ContentType "application/json; charset=utf-8" `
    -Body ([Text.Encoding]::UTF8.GetBytes($loginJson)) `
    -TimeoutSec 30
if ($null -eq $login -or $login.code -ne 200 -or [string]::IsNullOrWhiteSpace([string]$login.data.token)) {
    throw "Administrator login failed."
}
$script:Headers = @{ Authorization = "Bearer $($login.data.token)" }

$stamp = Get-Date -Format "yyyyMMddHHmmss"
$libraryId = $null
$itemId = $null
$deviceId = $null
$workOrderId = $null
$teamId = $null
$attachmentId = $null
$results = New-Object System.Collections.Generic.List[string]

try {
    $library = Invoke-Api Post "/api/knowledge/libraries" @{
        name = "crud-lib-$stamp"
        description = "create-check"
        knowledgeType = "text"
    }
    $libraryId = [long]$library.id
    $libraries = @(Invoke-Api Get "/api/knowledge/libraries")
    Assert-True (@($libraries | Where-Object { [long]$_.id -eq $libraryId }).Count -eq 1) "Library read failed."

    $library = Invoke-Api Put "/api/knowledge/libraries/$libraryId" @{
        name = "crud-lib-updated-$stamp"
        description = "update-check"
    }
    Assert-True ([string]$library.name -eq "crud-lib-updated-$stamp") "Library update failed."

    $item = Invoke-Api Post "/api/knowledge/items" @{
        title = "crud-item-$stamp"
        content = "bearing temperature inspection content"
        libraryId = $libraryId
        knowledgeType = "text"
    }
    $itemId = [long]$item.id
    $detail = Invoke-Api Get "/api/knowledge/$itemId"
    Assert-True ([long]$detail.id -eq $itemId) "Knowledge item read failed."

    $item = Invoke-Api Put "/api/knowledge/items/$itemId" @{
        title = "crud-item-updated-$stamp"
        content = "updated bearing lubrication inspection content"
    }
    Assert-True ([string]$item.title -eq "crud-item-updated-$stamp") "Knowledge item update failed."

    Invoke-Api Delete "/api/knowledge/items/$itemId" | Out-Null
    Assert-ApiFailure Get "/api/knowledge/$itemId"
    $itemId = $null
    Invoke-Api Delete "/api/knowledge/libraries/$libraryId" | Out-Null
    $libraries = @(Invoke-Api Get "/api/knowledge/libraries")
    Assert-True (@($libraries | Where-Object { [long]$_.id -eq $libraryId }).Count -eq 0) "Library delete failed."
    $libraryId = $null
    $results.Add("knowledge library/item CRUD: PASS")

    $device = Invoke-Api Post "/api/devices" @{
        deviceCode = "CRUD-$stamp"
        deviceName = "crud-device-$stamp"
        deviceModel = "CRUD-MODEL"
        category = "test-device"
        area = "test-area"
        manufacturer = "test-maker"
        runningStatus = "running"
        description = "create-check"
    }
    $deviceId = [long]$device.id
    $device = Invoke-Api Get "/api/devices/$deviceId"
    Assert-True ([long]$device.id -eq $deviceId) "Device read failed."

    $device = Invoke-Api Put "/api/devices/$deviceId" @{
        deviceName = "crud-device-updated-$stamp"
        description = "update-check"
    }
    Assert-True ([string]$device.deviceName -eq "crud-device-updated-$stamp") "Device update failed."

    $workOrder = Invoke-Api Post "/api/work-orders" @{
        deviceId = $deviceId
        title = "crud-order-$stamp"
        problemDesc = "test fault"
        priority = "medium"
        contact = "tester"
    }
    $workOrderId = [string]$workOrder.id
    $workOrder = Invoke-Api Get "/api/work-orders/$workOrderId"
    Assert-True ([string]$workOrder.id -eq $workOrderId) "Work-order read failed."

    $workOrder = Invoke-Api Put "/api/work-orders/$workOrderId" @{
        title = "crud-order-updated-$stamp"
        problemDesc = "updated fault"
    }
    Assert-True ([string]$workOrder.title -eq "crud-order-updated-$stamp") "Work-order update failed."

    Invoke-Api Post "/api/work-orders/batch" @{
        action = "delete"
        ids = @($workOrderId)
        payload = @{}
    } | Out-Null
    Assert-ApiFailure Get "/api/work-orders/$workOrderId"
    $workOrderId = $null
    Invoke-Api Delete "/api/devices/$deviceId" | Out-Null
    $devices = @(Invoke-Api Get "/api/devices?keyword=CRUD-$stamp")
    Assert-True (@($devices | Where-Object { [long]$_.id -eq $deviceId }).Count -eq 0) "Device delete failed."
    $deviceId = $null
    $results.Add("device/work-order CRUD: PASS")

    $teamCode = "C$($stamp.Substring(6))"
    $team = Invoke-Api Post "/api/maintenance-teams" @{
        teamCode = $teamCode
        teamName = "crud-team-$stamp"
        specialty = "general"
        description = "create-check"
    }
    $teamId = [long]$team.id
    $team = Invoke-Api Get "/api/maintenance-teams/$teamId"
    Assert-True ([long]$team.id -eq $teamId) "Maintenance-team read failed."

    $team = Invoke-Api Put "/api/maintenance-teams/$teamId" @{
        teamName = "crud-team-updated-$stamp"
        description = "update-check"
    }
    Assert-True ([string]$team.teamName -eq "crud-team-updated-$stamp") "Maintenance-team update failed."
    Invoke-Api Delete "/api/maintenance-teams/$teamId" | Out-Null
    $teams = @(Invoke-Api Get "/api/maintenance-teams?includeDisabled=true")
    Assert-True (@($teams | Where-Object { [long]$_.id -eq $teamId }).Count -eq 0) "Maintenance-team delete failed."
    $teamId = $null
    $results.Add("maintenance team CRUD: PASS")

    $attachment = Invoke-Api Post "/api/attachments" @{
        name = "crud-$stamp.txt"
        type = "text/plain"
        size = 12
    }
    $attachmentId = [long]$attachment.id
    $attachment = Invoke-Api Get "/api/attachments/$attachmentId"
    Assert-True ([long]$attachment.id -eq $attachmentId) "Attachment read failed."
    Invoke-Api Delete "/api/attachments/$attachmentId" | Out-Null
    Assert-ApiFailure Get "/api/attachments/$attachmentId"
    $attachmentId = $null
    $results.Add("attachment CRD: PASS (file metadata is immutable)")

    $results
} finally {
    if ($attachmentId) { try { Invoke-Api Delete "/api/attachments/$attachmentId" | Out-Null } catch {} }
    if ($workOrderId) {
        try {
            Invoke-Api Post "/api/work-orders/batch" @{ action = "delete"; ids = @($workOrderId); payload = @{} } | Out-Null
        } catch {}
    }
    if ($itemId) { try { Invoke-Api Delete "/api/knowledge/items/$itemId" | Out-Null } catch {} }
    if ($libraryId) { try { Invoke-Api Delete "/api/knowledge/libraries/$libraryId" | Out-Null } catch {} }
    if ($deviceId) { try { Invoke-Api Delete "/api/devices/$deviceId" | Out-Null } catch {} }
    if ($teamId) { try { Invoke-Api Delete "/api/maintenance-teams/$teamId" | Out-Null } catch {} }
}
