<#
.SYNOPSIS
    Shiroha Quiz Web 版的本地页面与 WebDAV 服务。

.DESCRIPTION
    由「打开Shiroha Quiz.cmd」调用，使用 Windows 自带的 PowerShell。
    WebDAV 请求由本机发给配置的服务，远端无需为浏览器开启 CORS。

    监听地址默认是 http://127.0.0.1:51735
    这一点不能改 —— 浏览器按「协议 + 主机 + 端口」隔离 LocalStorage，
    换端口等于换来源，用户已有的题库会全部看不见。
    只绑定回环地址，不对局域网暴露。


.PARAMETER Port
    监听端口，默认 51735。除非端口确实被占用，否则不要修改。

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File .\serve.ps1
#>
[CmdletBinding()]
param([int]$Port = 51735)

$ErrorActionPreference = 'Stop'
$rootPrefix = [System.IO.Path]::GetFullPath($PSScriptRoot).TrimEnd('\') + '\'
$origin = "http://127.0.0.1:$Port"

Add-Type -AssemblyName System.Net.Http
$webdavHandler = [System.Net.Http.HttpClientHandler]::new()
$webdavHandler.AllowAutoRedirect = $false
$webdavHandler.UseCookies = $false
$webdavHandler.AutomaticDecompression = [System.Net.DecompressionMethods]'GZip, Deflate'
$webdavClient = [System.Net.Http.HttpClient]::new($webdavHandler)
$webdavClient.Timeout = [System.Threading.Timeout]::InfiniteTimeSpan
$webdavClient.MaxResponseContentBufferSize = 64MB

function Invoke-WebdavRequest($context) {
    $request = $context.Request
    $response = $context.Response
    # A plain cross-origin form cannot supply the marker, and we do not grant CORS.
    if ($request.HttpMethod -cne 'POST' -or $request.Headers['Origin'] -cne $origin -or
        $request.Headers['X-Shiroha-WebDAV'] -cne '1') {
        $response.StatusCode = 403
        return
    }

    $response.Headers['X-Shiroha-WebDAV'] = '1'
    $response.Headers['Cache-Control'] = 'no-store'
    $response.Headers['X-Content-Type-Options'] = 'nosniff'
    $response.ContentType = 'application/octet-stream'

    $method = $request.Headers['X-WebDAV-Method']
    $depth = $request.Headers['Depth']
    $authorization = $request.Headers['Authorization']
    $target = $null
    $match = $request.Headers['If-Match']
    $none = $request.Headers['If-None-Match']
    if ($method -cnotin @('PROPFIND', 'MKCOL', 'GET', 'PUT', 'DELETE') -or
        ($match -and ($none -or $match -cnotmatch '^"[\x21\x23-\x7e]*"$')) -or
        ($none -and $none -cne '*') -or
        ($method -ceq 'PROPFIND' -and $depth -cnotin @('0', '1')) -or
        ($authorization -and $authorization -cnotmatch '^Basic [A-Za-z0-9+/]+={0,2}$') -or
        -not [uri]::TryCreate($request.Headers['X-WebDAV-URL'], [UriKind]::Absolute, [ref]$target) -or
        $target.Scheme -notin @('http', 'https') -or $target.UserInfo -or $target.Query -or $target.Fragment -or
        $target.GetLeftPart([UriPartial]::Authority) -eq $origin -or
        ($method -ceq 'DELETE' -and $target.AbsolutePath -cnotmatch '/ShirohaQuiz/Sync/v1/probe-[0-9a-f]{32}\.json$')) {
        $response.StatusCode = 400
        $response.Headers['X-WebDAV-Error'] = 'invalid'
        return
    }

    $hasBody = $method -cin @('PROPFIND', 'PUT')
    if ($hasBody -and ($request.ContentLength64 -lt 0 -or $request.ContentLength64 -gt 64MB)) {
        $response.StatusCode = 413
        return
    }

    $forward = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::new($method), $target)
    $upstream = $null
    $timeoutMs = 28000
    if ($request.Headers['X-WebDAV-Long-Request'] -ceq '1' -and $method -cin @('GET', 'PUT')) {
        $timeoutMs = 118000
    }
    $cancel = [System.Threading.CancellationTokenSource]::new($timeoutMs)
    try {
        if ($authorization) { $forward.Headers.Add('Authorization', $authorization) }
        if ($match) { $forward.Headers.Add('If-Match', $match) }
        if ($none) { $forward.Headers.Add('If-None-Match', $none) }
        if ($method -ceq 'PROPFIND') { $forward.Headers.Add('Depth', $depth) }
        if ($hasBody) {
            $forward.Content = [System.Net.Http.StreamContent]::new($request.InputStream)
            $forward.Content.Headers.ContentLength = $request.ContentLength64
            $mediaType = if ($method -ceq 'PROPFIND') { 'application/xml' } else { 'application/json' }
            $forward.Content.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::new($mediaType)
            $forward.Content.Headers.ContentType.CharSet = 'utf-8'
        }

        $upstream = $webdavClient.SendAsync($forward, $cancel.Token).GetAwaiter().GetResult()
        $response.StatusCode = [int]$upstream.StatusCode
        if ($null -ne $upstream.Headers.ETag) { $response.Headers['ETag'] = $upstream.Headers.ETag.ToString() }
        if ($response.StatusCode -in @(200, 207)) {
            $bytes = $upstream.Content.ReadAsByteArrayAsync().GetAwaiter().GetResult()
            $response.ContentLength64 = $bytes.Length
            $response.OutputStream.Write($bytes, 0, $bytes.Length)
        }
    }
    catch [System.OperationCanceledException] {
        $response.StatusCode = 504
        $response.Headers['X-WebDAV-Error'] = 'timeout'
    }
    catch [System.Net.Http.HttpRequestException] {
        $response.StatusCode = 502
        $response.Headers['X-WebDAV-Error'] = 'upstream'
    }
    finally {
        if ($null -ne $upstream) { $upstream.Dispose() }
        $forward.Dispose()
        $cancel.Dispose()
    }
}

# 扩展名 → MIME 类型。
# .mjs 和 .wasm 必须正确：前者是 ES module（PDF.js 主模块），
# 后者供 PDF.js 走 WebAssembly.instantiateStreaming。
# 这两处 MIME 不对，浏览器会直接拒绝加载，而不是降级。
$MimeMap = @{
    '.html'  = 'text/html; charset=utf-8'
    '.js'    = 'text/javascript; charset=utf-8'
    '.mjs'   = 'text/javascript; charset=utf-8'
    '.css'   = 'text/css; charset=utf-8'
    '.json'  = 'application/json; charset=utf-8'
    '.txt'   = 'text/plain; charset=utf-8'
    '.svg'   = 'image/svg+xml'
    '.png'   = 'image/png'
    '.jpg'   = 'image/jpeg'
    '.jpeg'  = 'image/jpeg'
    '.gif'   = 'image/gif'
    '.webp'  = 'image/webp'
    '.ico'   = 'image/x-icon'
    '.wasm'  = 'application/wasm'
    '.woff'  = 'font/woff'
    '.woff2' = 'font/woff2'
    '.ttf'   = 'font/ttf'
    '.otf'   = 'font/otf'
    '.pdf'   = 'application/pdf'
    '.docx'  = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
    '.xlsx'  = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
    '.zip'   = 'application/zip'
    '.bcmap' = 'application/octet-stream'
    '.pfb'   = 'application/octet-stream'
}

$listener = New-Object System.Net.HttpListener
$listener.Prefixes.Add("$origin/")
$listener.Start()
Write-Host "Shiroha Quiz 本地服务已启动：http://127.0.0.1:$Port/"
Write-Host '关闭本窗口即停止服务。'

try {
    while ($listener.IsListening) {
        $context = $listener.GetContext()
        $response = $context.Response
        try {
            if ($context.Request.RawUrl -ceq '/__shiroha/webdav') {
                Invoke-WebdavRequest $context
                continue
            }
            $relative = [System.Uri]::UnescapeDataString($context.Request.Url.AbsolutePath).TrimStart('/')
            if ([string]::IsNullOrEmpty($relative)) { $relative = 'index.html' }

            $full = [System.IO.Path]::GetFullPath((Join-Path $rootPrefix $relative))

            if (-not $full.StartsWith($rootPrefix, [System.StringComparison]::OrdinalIgnoreCase)) {
                # 目录穿越：规范化后跑到了应用目录之外
                $response.StatusCode = 403
            }
            elseif (Test-Path -LiteralPath $full -PathType Leaf) {
                $extension = [System.IO.Path]::GetExtension($full).ToLowerInvariant()
                if ($extension -eq '.html') {
                    $response.Headers['X-Frame-Options'] = 'DENY'
                    $response.Headers['X-Shiroha-WebDAV'] = '1'
                }
                $contentType = 'application/octet-stream'
                if ($MimeMap.ContainsKey($extension)) { $contentType = $MimeMap[$extension] }
                $response.ContentType = $contentType
                $bytes = [System.IO.File]::ReadAllBytes($full)
                $response.ContentLength64 = $bytes.Length
                $response.OutputStream.Write($bytes, 0, $bytes.Length)
            }
            else {
                $response.StatusCode = 404
            }
        }
        catch {
            try { $response.StatusCode = 500 } catch { }
        }
        finally {
            $response.Close()
        }
    }
}
finally {
    $listener.Stop()
    $listener.Close()
    $webdavClient.Dispose()
}
