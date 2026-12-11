$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080/api'
$month = (Get-Date).AddMonths(-1).ToString('yyyy-MM')

function Show($label, $obj) {
    Write-Output "---- $label"
    $obj | ConvertTo-Json -Depth 8
}

# 1. login as admin
$login = Invoke-RestMethod -Method Post -Uri "$base/auth/login" -ContentType 'application/json' -Body '{"username":"admin","password":"admin123"}'
Show 'LOGIN admin' $login

# 2. login as member
$memberLogin = Invoke-RestMethod -Method Post -Uri "$base/auth/login" -ContentType 'application/json' -Body '{"username":"rafi","password":"member123"}'
Show 'LOGIN rafi' $memberLogin

# 3. members list
$members = Invoke-RestMethod -Uri "$base/members?month=$month"
Write-Output "---- MEMBERS: $($members.Count)"

# 4. monthly report
$report = Invoke-RestMethod -Uri "$base/reports/monthly?month=$month"
Show 'REPORT' $report

# 5. member dashboard
$dash = Invoke-RestMethod -Uri "$base/reports/dashboard/$($memberLogin.userId)?month=$month"
Write-Output "---- DASHBOARD rafi: rate=$($dash.mealRate) meals=$($dash.totalMeals) deposit=$($dash.totalDeposit) due=$($dash.due)"

# 6. record a meal for today
$today = (Get-Date).ToString('yyyy-MM-dd')
$body = @{ memberId = $memberLogin.userId; date = $today; breakfast = 1; lunch = 1; dinner = 0; note = 'API test' } | ConvertTo-Json
$meal = Invoke-RestMethod -Method Post -Uri "$base/meals" -ContentType 'application/json' -Body $body
Show 'MEAL saved' $meal

# 7. deposit
$depBody = @{ memberId = $memberLogin.userId; date = $today; amount = 500.50; paymentMethod = 'BKASH'; note = 'test' } | ConvertTo-Json
$dep = Invoke-RestMethod -Method Post -Uri "$base/money/deposits" -ContentType 'application/json' -Body $depBody
Show 'DEPOSIT saved' $dep

# 8. bazar expense
$expBody = @{ kind = 'BAZAR'; date = $today; amount = 250; category = 'Rice'; marketOrVendor = 'Local Market'; note = 'test' } | ConvertTo-Json
$exp = Invoke-RestMethod -Method Post -Uri "$base/money/expenses" -ContentType 'application/json' -Body $expBody
Show 'EXPENSE saved' $exp

# 9. transactions
$txs = Invoke-RestMethod -Uri "$base/money/transactions?month=$month"
Write-Output "---- TRANSACTIONS in $month : $($txs.Count)"

# 10. create a member
$newBody = @{ username = 'shifat'; password = 'member123'; fullName = 'Shifat Hossain'; phone = '018'; roomNo = 'D-1' } | ConvertTo-Json
$newMember = Invoke-RestMethod -Method Post -Uri "$base/members" -ContentType 'application/json' -Body $newBody
Show 'MEMBER created' $newMember

# 11. invalid deposit -> expect 400 with our message
try {
    Invoke-RestMethod -Method Post -Uri "$base/money/deposits" -ContentType 'application/json' -Body (@{ memberId = 1; date = $today; amount = 0 } | ConvertTo-Json)
} catch {
    Write-Output "---- INVALID DEPOSIT -> $($_.Exception.Response.StatusCode.value__) : $((New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd())"
}

# 12. wrong password -> expect 400
try {
    Invoke-RestMethod -Method Post -Uri "$base/auth/login" -ContentType 'application/json' -Body '{"username":"admin","password":"nope"}'
} catch {
    Write-Output "---- WRONG PASSWORD -> $($_.Exception.Response.StatusCode.value__) : $((New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd())"
}

# 13. unknown member -> expect 404
try {
    Invoke-RestMethod -Uri "$base/members/9999"
} catch {
    Write-Output "---- UNKNOWN MEMBER -> $($_.Exception.Response.StatusCode.value__) : $((New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd())"
}

# 14. text report
$text = Invoke-WebRequest -Uri "$base/reports/monthly/text?month=$month" -UseBasicParsing
Write-Output "---- TEXT REPORT (first 400 chars)"
Write-Output $text.Content.Substring(0, [Math]::Min(400, $text.Content.Length))
