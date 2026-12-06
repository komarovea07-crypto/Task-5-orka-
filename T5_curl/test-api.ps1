# Проверка REST API проекта 5ORKA через curl.exe (Windows PowerShell)
# Перед запуском сначала запустите REST-сервер в отдельном окне: run-server.bat
$ErrorActionPreference = 'Stop'
$baseUrl = 'http://localhost:8080'

# В Windows PowerShell команда curl может быть псевдонимом Invoke-WebRequest.
# Поэтому здесь явно вызывается curl.exe.
function Invoke-ApiRequest {
    param(
        [string]$Title,
        [string]$Method,
        [string]$Path,
        [object]$Body = $null
    )

    Write-Host "`n============================================================" -ForegroundColor Cyan
    Write-Host $Title -ForegroundColor Cyan
    Write-Host "Запрос: $Method $baseUrl$Path" -ForegroundColor Gray
    $argsList = @('-sS', '-i', '-X', $Method, "$baseUrl$Path", '-H', 'Accept: application/json')
    $tempFile = $null

    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 10
        $tempFile = Join-Path $env:TEMP ("5orka-request-{0}.json" -f [guid]::NewGuid().ToString('N'))
        # Записываем JSON в UTF-8 без BOM, чтобы Jackson корректно прочитал тело запроса.
        [System.IO.File]::WriteAllText($tempFile, $json, (New-Object System.Text.UTF8Encoding -ArgumentList $false))
        $argsList += @('-H', 'Content-Type: application/json', '--data-binary', "@$tempFile")
        Write-Host 'Тело запроса:' -ForegroundColor DarkGray
        Write-Host $json
    }

    try {
        & curl.exe @argsList
        if ($LASTEXITCODE -ne 0) {
            Write-Host "curl завершился с кодом $LASTEXITCODE. Проверьте, запущен ли сервер на порту 8080." -ForegroundColor Red
        }
    }
    finally {
        if ($tempFile -and (Test-Path $tempFile)) { Remove-Item $tempFile -Force }
    }
}

Write-Host 'Проверка доступности REST API 5ORKA' -ForegroundColor Green
Write-Host 'Убедитесь, что сервер запущен в другом окне PowerShell.' -ForegroundColor Yellow

# Для каждого запуска создаём уникальный Email, чтобы повторный запуск скрипта
# не завершался ошибкой дублирования записи в постоянной базе H2.
$uniquePart = Get-Date -Format 'yyyyMMddHHmmss'
$email = "curl.test.$uniquePart@example.com"

Invoke-ApiRequest -Title '1. Получить все подписки (ожидается HTTP 200)' -Method 'GET' -Path '/api/subscriptions'
Invoke-ApiRequest -Title '2. Получить VIP-подписки (ожидается HTTP 200)' -Method 'GET' -Path '/api/subscriptions/vip?min=1000'

$newSubscription = @{
    email = $email
    phone = '+79990000001'
    ownerName = 'Тестовый пользователь curl'
    type = 'USER'
    planName = 'VIP'
    basePrice = 2000.0
    licensesCount = 1
    options = @(
        @{ name = 'Meet & Geet'; price = 200.0 },
        @{ name = 'Парковка'; price = 100.0 }
    )
}
Invoke-ApiRequest -Title '3. Создать подписку (ожидается HTTP 201 Created)' -Method 'POST' -Path '/api/subscriptions' -Body $newSubscription

Invoke-ApiRequest -Title '4. Снова получить все подписки (ожидается HTTP 200; новая запись должна быть в JSON)' -Method 'GET' -Path '/api/subscriptions'
Invoke-ApiRequest -Title '5. Оплатить созданную подписку (ожидается HTTP 200)' -Method 'POST' -Path '/api/billing/pay' -Body @{ email = $email }
Invoke-ApiRequest -Title '6. Повторно оплатить тот же заказ (ожидается HTTP 400)' -Method 'POST' -Path '/api/billing/pay' -Body @{ email = $email }
Invoke-ApiRequest -Title '7. Оплатить несуществующий Email (ожидается HTTP 404)' -Method 'POST' -Path '/api/billing/pay' -Body @{ email = 'missing.curl@example.com' }

$invalidSubscription = @{
    email = "bad.phone.$uniquePart@example.com"
    phone = '9001234567'
    ownerName = 'Некорректный тест'
    type = 'USER'
    planName = 'STANDARD'
    basePrice = 2000.0
}
Invoke-ApiRequest -Title '8. Создать подписку с некорректным телефоном (ожидается HTTP 400)' -Method 'POST' -Path '/api/subscriptions' -Body $invalidSubscription

Write-Host "`nПроверка завершена. Email созданной тестовой записи: $email" -ForegroundColor Green
Write-Host 'Код HTTP находится в первой строке каждого ответа curl.exe (например, HTTP/1.1 201 Created).' -ForegroundColor Green
