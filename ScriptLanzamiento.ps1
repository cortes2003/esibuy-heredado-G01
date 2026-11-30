# ScriptLanzamiento.ps1
# Lanza todo el entorno de desarrollo de ESIBuy desde la raiz del repositorio:
#   1. Carga el .env de la raiz como variables de entorno de esta terminal.
#   2. Arranca Docker (MongoDB 27018 y Mailpit 8025) y, aplica a la base local (dentro del contenedor) la
#      migracion idempotente del estado EN_REVISION (nunca toca Atlas).
#   3. Arranca el backend (8080; 8443 con -Https) en una ventana nueva.
#   4. Arranca el frontend (43127) en otra ventana nueva. Con -Android, en su lugar compila la APK debug con la CA de este
#      equipo y, si hay un movil conectado por USB, la instala, la conecta con el backend (adb reverse) y la abre.
#
# Uso (PowerShell, desde la raiz):
#   .\ScriptLanzamiento.ps1           (HTTP)
#   .\ScriptLanzamiento.ps1 -Https    (HTTPS, HU-16: antes hay que generar .certs y definir ESIBUY_SSL_* en el .env)
#   .\ScriptLanzamiento.ps1 -Android  (app Android, HU-11: implica -Https; necesita el SDK de Android y, para instalar,
#                                      el movil con la depuracion por USB activada)
# Si PowerShell bloquea la ejecucion de scripts:
#   powershell -ExecutionPolicy Bypass -File .\ScriptLanzamiento.ps1
#
# Para parar: cierra las ventanas del backend y del frontend y ejecuta "docker compose down".
# El script no imprime nunca los valores del .env (son secretos).
# Nota: el texto del script va sin tildes a proposito, para que PowerShell 5.1 lo lea bien.

param([switch]$Https, [switch]$Android)

# La app Android solo habla con el backend HTTPS
if ($Android) { $Https = $true }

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

# Comprobaciones del modo Android antes de arrancar nada
if ($Android) {
    if (-not (Test-Path (Join-Path $raiz '.certs\ca.crt'))) {
        Write-Host '[ERROR] Falta .certs\ca.crt: genera los certificados locales (ver CLAUDE.md, HU-16).' -ForegroundColor Red
        exit 1
    }
    if (-not (Test-Path (Join-Path $raiz 'frontend\android'))) {
        Write-Host '[ERROR] No existe frontend\android: esta rama no tiene la app Android (HU-11).' -ForegroundColor Red
        exit 1
    }
    if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
    $adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
    if (-not (Test-Path $adb)) {
        Write-Host "[ERROR] No se encuentra adb en $adb. Instala el SDK de Android o define ANDROID_HOME." -ForegroundColor Red
        exit 1
    }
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

# ---------- 4. App Android (solo con -Android; no arranca el frontend web) ----------
if ($Android) {
    Write-Host '[4/4] Compilando la app Android (la primera vez tarda varios minutos) ...' -ForegroundColor Cyan
    $frontend = Join-Path $raiz 'frontend'
    Set-Location $frontend

    if (-not (Test-Path 'node_modules\@capacitor\cli')) {
        npm ci
        if ($LASTEXITCODE -ne 0) {
            Write-Host '[ERROR] npm ci fallo. Si hay un "ng serve" en marcha, cierralo y vuelve a ejecutar el script.' -ForegroundColor Red
            Set-Location $raiz
            exit 1
        }
    }
    npm run build:https
    if ($LASTEXITCODE -ne 0) {
        Write-Host '[ERROR] Fallo la compilacion del frontend.' -ForegroundColor Red
        Set-Location $raiz
        exit 1
    }

    # La APK debug solo confia en la CA incluida en el proyecto, y cada equipo tiene la suya: se copia la de este equipo
    # solo mientras se compila y despues se deja el fichero como estaba, para que no acabe en un commit.
    $certificadoApp = Join-Path $frontend 'android\app\src\debug\res\raw\esibuy_ca.pem'
    $generados = @('android\app\capacitor.build.gradle', 'android\capacitor.settings.gradle') | ForEach-Object { Join-Path $frontend $_ }
    $originales = @{}
    foreach ($fichero in @($certificadoApp) + $generados) { $originales[$fichero] = [IO.File]::ReadAllBytes($fichero) }
    $compilada = $false
    try {
        Copy-Item (Join-Path $raiz '.certs\ca.crt') $certificadoApp -Force
        npx cap sync android
        if ($LASTEXITCODE -eq 0) {
            Set-Location (Join-Path $frontend 'android')
            .\gradlew.bat assembleDebug
            $compilada = ($LASTEXITCODE -eq 0)
        }
    } finally {
        Set-Location $raiz
        [IO.File]::WriteAllBytes($certificadoApp, $originales[$certificadoApp])
        # "cap sync" cambia los finales de linea de estos ficheros: se restauran solo si el contenido es el mismo
        foreach ($fichero in $generados) {
            $antes = [Text.Encoding]::UTF8.GetString($originales[$fichero]) -replace "`r", ''
            $despues = [IO.File]::ReadAllText($fichero) -replace "`r", ''
            if ($antes -ceq $despues) { [IO.File]::WriteAllBytes($fichero, $originales[$fichero]) }
        }
    }
    if (-not $compilada) {
        Write-Host '[ERROR] No se pudo generar la APK. Si falla por rutas largas o ficheros bloqueados, pausa OneDrive y repite.' -ForegroundColor Red
        exit 1
    }
    $apk = Join-Path $frontend 'android\app\build\outputs\apk\debug\app-debug.apk'
    Write-Host "      APK generada: $apk"

    # El servidor de adb se arranca aparte: si lo lanza el "adb devices" de abajo, hereda su salida y puede dejar el script
    # esperando indefinidamente.
    (Start-Process -FilePath $adb -ArgumentList 'start-server' -WindowStyle Hidden -PassThru).WaitForExit()

    # Primer dispositivo autorizado (los "unauthorized" u "offline" no cuentan)
    $dispositivos = @(& $adb devices | Where-Object { $_ -match '^(\S+)\s+device$' } | ForEach-Object { ($_ -split '\s+')[0] })
    if ($dispositivos.Count -eq 0) {
        Write-Host '[AVISO] No hay ningun movil autorizado: no se instala la app. Activa la depuracion por USB, conecta el movil,' -ForegroundColor Yellow
        Write-Host '        acepta el aviso en su pantalla y vuelve a ejecutar el script.' -ForegroundColor Yellow
        exit 1
    }
    $movil = $dispositivos[0]
    if ($dispositivos.Count -gt 1) {
        Write-Host "[AVISO] Hay varios dispositivos; se usa $movil." -ForegroundColor Yellow
    }

    Write-Host '      esperando al backend ...'
    $respondeBackend = $false
    for ($i = 0; $i -lt 180 -and -not $respondeBackend; $i++) {
        if (Puerto-Ocupado $puertoBackend) { $respondeBackend = $true } else { Start-Sleep -Seconds 1 }
    }
    if (-not $respondeBackend) {
        Write-Host "[AVISO] El backend no escucha en $puertoBackend tras 3 minutos: revisa su ventana." -ForegroundColor Yellow
    }

    # El movil llega al backend de este PC por el cable: su localhost:8443 se redirige al del ordenador
    & $adb -s $movil reverse "tcp:$puertoBackend" "tcp:$puertoBackend"
    if ($LASTEXITCODE -ne 0) {
        Write-Host '[ERROR] adb reverse fallo. Reconecta el movil y vuelve a ejecutar el script.' -ForegroundColor Red
        exit 1
    }
    & $adb -s $movil install -r $apk
    if ($LASTEXITCODE -ne 0) {
        Write-Host '[ERROR] No se pudo instalar la APK. Si ya hay una ESIBuy firmada con otra clave, desinstalala del movil.' -ForegroundColor Red
        exit 1
    }
    & $adb -s $movil shell am start -n com.esibuy.app/.MainActivity

    Write-Host ''
    Write-Host 'App instalada y abierta en el movil.' -ForegroundColor Green
    Write-Host "  Backend  : https://localhost:$puertoBackend"
    Write-Host '  Mantente conectado por USB. Si desconectas el cable o reinicias el movil, vuelve a ejecutar el script.'
    exit 0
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
