# ScriptLanzamiento.ps1
# Lanza todo el entorno de desarrollo de ESIBuy desde la raiz del repositorio:
#   1. Carga el .env de la raiz como variables de entorno de esta terminal.
#   2. Arranca Docker (MongoDB 27018 y Mailpit 8025) y, aplica a la base local (dentro del contenedor) la
#      migracion idempotente del estado EN_REVISION (nunca toca Atlas).
#   3. Arranca el backend (8080; 8443 con -Https) en una ventana nueva.
#   4. Arranca el frontend (43127) en otra ventana nueva.
#
# Uso (PowerShell, desde la raiz):
#   .\ScriptLanzamiento.ps1           (HTTP)
#   .\ScriptLanzamiento.ps1 -Https    (HTTPS, HU-16: antes hay que generar .certs y definir ESIBUY_SSL_* en el .env)
# Si PowerShell bloquea la ejecucion de scripts:
#   powershell -ExecutionPolicy Bypass -File .\ScriptLanzamiento.ps1
#
# Para parar: cierra las ventanas del backend y del frontend y ejecuta "docker compose down".
# El script no imprime nunca los valores del .env (son secretos).
# Nota: el texto del script va sin tildes a proposito, para que PowerShell 5.1 lo lea bien.

param([switch]$Https)

$raiz = $PSScriptRoot
Set-Location $raiz

function Puerto-Ocupado([int]$puerto) {
    return [bool](Get-NetTCPConnection -LocalPort $puerto -State Listen -ErrorAction SilentlyContinue)
}

# ---------- 1. .env ----------
$archivoEnv = Join-Path $raiz '.env'
if (-not (Test-Path $archivoEnv)) {
    Write-Host "[ERROR] No existe $archivoEnv. Crealo con ESIBUY_PEPPER y MONGODB_URI (ver CLAUDE.md)." -ForegroundColor Red
    exit 1
}
Write-Host '[1/4] Cargando .env ...' -ForegroundColor Cyan
Get-Content $archivoEnv | ForEach-Object {
    if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*)$') {
        $nombre = $matches[1]
        $valor = $matches[2].Trim()
        # Quita un par de comillas (simples o dobles) que envuelva todo el valor, como hace docker compose
        if ($valor -match '^"(.*)"$' -or $valor -match "^'(.*)'$") { $valor = $matches[1] }
        Set-Item -Path "env:$nombre" -Value $valor
        Write-Host "      variable cargada: $nombre"
    }
}
if (-not $env:ESIBUY_PEPPER) {
    Write-Host '[ERROR] ESIBUY_PEPPER no esta definido en el .env: el backend no arrancaria.' -ForegroundColor Red
    exit 1
}

# Comprobaciones del modo HTTPS antes de arrancar nada
if ($Https) {
    $faltan = @('.certs\esibuy.p12', '.certs\localhost.crt', '.certs\localhost.key') | Where-Object { -not (Test-Path (Join-Path $raiz $_)) }
    if ($faltan -or -not $env:ESIBUY_SSL_PASSWORD -or -not $env:ESIBUY_SSL_KEY_STORE) {
        Write-Host '[ERROR] Falta la configuracion HTTPS: certificados en .certs y ESIBUY_SSL_PASSWORD y ESIBUY_SSL_KEY_STORE en el .env (ver CLAUDE.md, HU-16).' -ForegroundColor Red
        exit 1
    }
    $puertoBackend = 8443
    $esquema = 'https'
    # Comillas simples: Start-Process elimina las dobles y PowerShell partiria el argumento
    $argumentosBackend = " '-Dspring-boot.run.profiles=https'"
    $arranqueFrontend = 'npm run start:https'
} else {
    $puertoBackend = 8080
    $esquema = 'http'
    $argumentosBackend = ''
    $arranqueFrontend = 'npm start'
}

# ---------- 2. Docker ----------
Write-Host '[2/4] Arrancando Docker (MongoDB y Mailpit) ...' -ForegroundColor Cyan
docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host '[ERROR] Docker no responde. Abre Docker Desktop, espera a que arranque y vuelve a ejecutar el script.' -ForegroundColor Red
    exit 1
}
docker compose up -d
if ($LASTEXITCODE -ne 0) {
    Write-Host '[ERROR] docker compose fallo. Revisa que el .env no tenga comillas, espacios alrededor de "=" ni comandos pegados.' -ForegroundColor Red
    exit 1
}

# Espera a que MongoDB acepte conexiones (maximo 30 s)
$listo = $false
for ($i = 0; $i -lt 30 -and -not $listo; $i++) {
    try {
        $cliente = New-Object System.Net.Sockets.TcpClient
        $cliente.Connect('localhost', 27018)
        $cliente.Close()
        $listo = $true
    } catch {
        Start-Sleep -Seconds 1
    }
}
# El puerto lo abre Docker nada mas arrancar el contenedor, antes de que mongod este listo: se confirma con un ping dentro
# del contenedor (maximo 30 s mas) para que las migraciones de abajo no fallen por llegar demasiado pronto.
if ($listo) {
    $listo = $false
    for ($i = 0; $i -lt 30 -and -not $listo; $i++) {
        docker exec mongo-esibuy mongosh --quiet mongodb://localhost:27017/ESIBuy --eval 'db.runCommand({ ping: 1 }).ok' *> $null
        if ($LASTEXITCODE -eq 0) { $listo = $true } else { Start-Sleep -Seconds 1 }
    }
}
if (-not $listo) {
    Write-Host '[AVISO] MongoDB no responde en el puerto 27018 tras 30 s; se continua igualmente.' -ForegroundColor Yellow
} else {
    # Migracion del validador de usuarios (HU-13: estado EN_REVISION). Es idempotente y solo toca la base LOCAL: se
    # ejecuta DENTRO del contenedor mongo-esibuy (que ya trae mongosh), asi que no hace falta instalar nada y nunca usa
    # MONGODB_URI ni puede llegar a Atlas. Si falla (p. ej. la base aun esta vacia), avisa y sigue.
    $migracion = Join-Path $raiz 'backend\scripts_auxiliares\migracion-estado-en-revision.js'
    docker cp $migracion mongo-esibuy:/tmp/migracion-estado-en-revision.js *> $null
    if ($LASTEXITCODE -eq 0) {
        docker exec mongo-esibuy mongosh --quiet mongodb://localhost:27017/ESIBuy --file /tmp/migracion-estado-en-revision.js *> $null
    }
    if ($LASTEXITCODE -eq 0) {
        Write-Host '      validador de usuarios al dia (EN_REVISION)'
    } else {
        Write-Host '[AVISO] No se pudo aplicar la migracion del estado EN_REVISION en la base local (puede que aun este vacia). Se continua.' -ForegroundColor Yellow
    }

    # Migracion del validador de usuarios (HU-14: tercerFactor) y aviso de las cuentas ADMIN y VENDEDOR a las que faltan
    # factores obligatorios. Solo amplia el validador: no cambia documentos ni estados. Mismas garantias que la anterior.
    $migracionFactores = Join-Path $raiz 'backend\scripts_auxiliares\migracion-factores-hu14.js'
    docker cp $migracionFactores mongo-esibuy:/tmp/migracion-factores-hu14.js *> $null
    if ($LASTEXITCODE -eq 0) {
        docker exec mongo-esibuy mongosh --quiet mongodb://localhost:27017/ESIBuy --file /tmp/migracion-factores-hu14.js *> $null
    }
    if ($LASTEXITCODE -eq 0) {
        Write-Host '      validador de usuarios al dia (tercer factor)'
    } else {
        Write-Host '[AVISO] No se pudo aplicar la migracion del tercer factor (HU-14) en la base local (puede que aun este vacia). Se continua.' -ForegroundColor Yellow
    }
}

# ---------- 3. Backend ----------
Write-Host '[3/4] Arrancando backend ...' -ForegroundColor Cyan
if (Puerto-Ocupado $puertoBackend) {
    Write-Host "[AVISO] El puerto $puertoBackend ya esta ocupado (probablemente hay un backend en marcha). No se arranca otro." -ForegroundColor Yellow
    Write-Host "        Para ver quien lo usa: netstat -ano | findstr :$puertoBackend"
} else {
    $ordenBackend = "`$Host.UI.RawUI.WindowTitle = 'ESIBuy Backend'; Set-Location '$raiz\backend'; .\mvnw.cmd spring-boot:run$argumentosBackend"
    # La ventana nueva hereda las variables de entorno cargadas arriba
    Start-Process powershell -ArgumentList '-NoExit', '-Command', $ordenBackend
}

# ---------- 4. Frontend ----------
Write-Host '[4/4] Arrancando frontend ...' -ForegroundColor Cyan
if (Puerto-Ocupado 43127) {
    Write-Host '[AVISO] El puerto 43127 ya esta ocupado (probablemente hay un frontend en marcha). No se arranca otro.' -ForegroundColor Yellow
    Write-Host '        Si es del otro modo (HTTP/HTTPS), cierra su ventana y vuelve a ejecutar el script.'
} else {
    # npm ci solo si aun no se han instalado los paquetes
    $ordenFrontend = "`$Host.UI.RawUI.WindowTitle = 'ESIBuy Frontend'; Set-Location '$raiz\frontend'; if (-not (Test-Path node_modules)) { npm ci }; $arranqueFrontend"
    Start-Process powershell -ArgumentList '-NoExit', '-Command', $ordenFrontend
}

Write-Host ''
Write-Host 'Lanzado. El backend y el frontend tardan un poco en estar listos.' -ForegroundColor Green
Write-Host "  Frontend : ${esquema}://localhost:43127"
Write-Host "  Backend  : ${esquema}://localhost:$puertoBackend"
Write-Host '  Mailpit  : http://localhost:8025'
Write-Host '  MongoDB  : mongodb://localhost:27018/ESIBuy'
