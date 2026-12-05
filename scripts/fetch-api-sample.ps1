<#
.SYNOPSIS
  조달청 나라장터 OpenAPI를 호출해 응답을 docs/samples/ 에 저장한다. 인증키는 화면·파일 어디에도 남기지 않는다.

.DESCRIPTION
  인증키는 레포 루트 .env 의 DATA_GO_KR_SERVICE_KEY (Decoding 키) 에서 읽는다.
  Claude는 .env를 직접 읽지 못하게 막혀 있고, 이 스크립트만 키를 사용한다.

.EXAMPLE
  ./scripts/fetch-api-sample.ps1 -Api bid -Operation getBidPblancListInfoServc -Label 20261016-day `
    -Params @{ inqryDiv = '1'; inqryBgnDt = '202610160000'; inqryEndDt = '202610162359' } -NumOfRows 10
#>
param(
  [Parameter(Mandatory)] [ValidateSet('bid', 'scsbid', 'prespec', 'industry')] [string] $Api,
  [Parameter(Mandatory)] [string] $Operation,
  [Parameter(Mandatory)] [string] $Label,
  [hashtable] $Params = @{},
  [int] $NumOfRows = 10,
  [int] $PageNo = 1
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

$baseUrls = @{
  bid     = 'https://apis.data.go.kr/1230000/ad/BidPublicInfoService'
  scsbid  = 'https://apis.data.go.kr/1230000/as/ScsbidInfoService'
  prespec = 'https://apis.data.go.kr/1230000/ao/HrcspSsstndrdInfoService'
  industry = 'https://apis.data.go.kr/1230000/ao/IndstrytyBaseLawrgltInfoService'
}

# .env 에서 키 읽기 (값은 출력하지 않는다)
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) {
  Write-Error ".env 파일이 없습니다. 레포 루트에 DATA_GO_KR_SERVICE_KEY=<Decoding 키> 를 추가해 주세요."
}
$keyLine = Get-Content $envFile | Where-Object { $_ -match '^\s*DATA_GO_KR_SERVICE_KEY\s*=' } | Select-Object -First 1
if (-not $keyLine) {
  Write-Error ".env 에 DATA_GO_KR_SERVICE_KEY 가 없습니다."
}
$key = ($keyLine -split '=', 2)[1].Trim().Trim('"').Trim("'")

$query = [ordered]@{ numOfRows = $NumOfRows; pageNo = $PageNo; type = 'json' }
foreach ($k in $Params.Keys) { $query[$k] = $Params[$k] }
$qs = ($query.GetEnumerator() | ForEach-Object { "$($_.Key)=$([uri]::EscapeDataString([string]$_.Value))" }) -join '&'
$url = "$($baseUrls[$Api])/$Operation`?ServiceKey=$([uri]::EscapeDataString($key))&$qs"
$maskedUrl = "$($baseUrls[$Api])/$Operation`?ServiceKey=***&$qs"

Write-Host "호출: $maskedUrl"
try {
  $response = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 30
} catch {
  # 에러 메시지·응답에 키가 섞일 수 있어 키를 지우고 출력한다
  $msg = ($_.Exception.Message) -replace [regex]::Escape($key), '***'
  $errResponse = $_.Exception.Response
  if ($errResponse) {
    $reader = New-Object System.IO.StreamReader($errResponse.GetResponseStream(), [System.Text.Encoding]::UTF8)
    $errBody = ($reader.ReadToEnd()) -replace [regex]::Escape($key), '***'
    Write-Host "HTTP $([int]$errResponse.StatusCode) 응답 내용:"
    Write-Host ($errBody.Substring(0, [Math]::Min(500, $errBody.Length)))
  }
  Write-Host "참고: 403/401이면 키 미등록(승인 후 1~2시간)·Encoding/Decoding 키 혼동을 확인하세요. https가 안 되면 http로도 시도해 보세요."
  Write-Error $msg
}

# 응답 디코딩 (UTF-8)
$body = [System.Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
$body = $body -replace [regex]::Escape($key), '***'

$outDir = Join-Path $root "docs/samples/$Api"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$isJson = $body.TrimStart().StartsWith('{')
$ext = if ($isJson) { 'json' } else { 'xml' }
$outFile = Join-Path $outDir "$Operation`__$Label.$ext"
[System.IO.File]::WriteAllText($outFile, $body, (New-Object System.Text.UTF8Encoding $false))

# 요약 출력 (resultCode, totalCount, 받은 행 수)
if ($isJson) {
  $json = $body | ConvertFrom-Json
  $header = $json.response.header
  $bodyNode = $json.response.body
  $items = @($bodyNode.items)
  Write-Host "결과코드: $($header.resultCode) $($header.resultMsg)"
  Write-Host "전체 건수(totalCount): $($bodyNode.totalCount) / 받은 행: $($items.Count)"
} else {
  # 인증 오류 등은 XML로 온다
  Write-Host "XML 응답 (오류일 가능성 높음). 내용:"
  Write-Host ($body.Substring(0, [Math]::Min(500, $body.Length)))
}
Write-Host "저장: $($outFile.Substring($root.Length + 1))"
