\# Generación de APK Android — ESIBuy



\## Requisitos



\- Node.js y npm.

\- Android SDK y Java 21.

\- Dependencias del frontend instaladas con `npm install`.

\- Proyecto Android de Capacitor en `frontend/android`.



\## 1. Preparar el keystore



El keystore de firma se guarda \*\*fuera del repositorio Git\*\*.



En el equipo de desarrollo se utiliza:



`%USERPROFILE%\\android-keystores\\esibuy-release.jks`



El alias de la clave es `esibuy`.



Las credenciales se configuran en el archivo personal:



`%USERPROFILE%\\.gradle\\gradle.properties`



Con las siguientes propiedades:



```properties

ESIBUY\_RELEASE\_STORE\_FILE=RUTA\_ABSOLUTA\_AL\_KEYSTORE

ESIBUY\_RELEASE\_STORE\_PASSWORD=CONTRASEÑA\_PRIVADA

ESIBUY\_RELEASE\_KEY\_ALIAS=esibuy

ESIBUY\_RELEASE\_KEY\_PASSWORD=CONTRASEÑA\_PRIVADA

```



No se deben incluir contraseñas ni claves privadas en Git.



\*\*Conservar el keystore original es imprescindible para firmar futuras actualizaciones de la aplicación.\*\*



\## 2. Compilar Angular



Desde `frontend`:



```powershell

npm run build -- --configuration production,https

```



Esta configuración utiliza el backend HTTPS local `https://localhost:8443`. Sirve para pruebas locales, no para distribuir una APK funcional de forma independiente.



Para una distribución real, se debe configurar primero una URL de backend HTTPS accesible desde los dispositivos en `environment.android.ts` y compilar con:



```powershell

npm run build -- --configuration production,android

```



No utilizar la URL provisional del entorno Android para una entrega funcional.



\## 3. Sincronizar Capacitor



Desde `frontend`:



```powershell

npx cap sync android

```



\## 4. Generar la APK release



Desde `frontend/android`:



```powershell

.\\gradlew.bat assembleRelease

```



Gradle aplica la minimización R8, la reducción de recursos y la firma configurada en `app/build.gradle`.



Archivo generado:



`frontend/android/app/build/outputs/apk/release/app-release.apk`



\## 5. Verificar la firma



Utilizar `apksigner` desde las herramientas del Android SDK:



```powershell

\& "$env:LOCALAPPDATA\\Android\\Sdk\\build-tools\\36.0.0\\apksigner.bat" verify --verbose --print-certs ".\\app\\build\\outputs\\apk\\release\\app-release.apk"

```



La versión generada durante la HU-11 se verificó correctamente con firma APK Signature Scheme v2 y certificado `CN=ESIBuy`.



\## 6. Instalar la APK



Con un dispositivo conectado y reconocido por ADB, desde `frontend/android`:



```powershell

\& "$env:LOCALAPPDATA\\Android\\Sdk\\platform-tools\\adb.exe" install ".\\app\\build\\outputs\\apk\\release\\app-release.apk"

```



Si existe una versión debug instalada con una firma diferente, Android no permitirá instalar la release encima. En ese caso, será necesario desinstalar la versión anterior, teniendo en cuenta que se perderán sus datos locales.



\## 7. Consideraciones HTTPS



\- La APK release no confía en la CA local de desarrollo mediante `debug-overrides`.

\- La APK debug utiliza la CA local para las pruebas con Spring Boot mediante `adb reverse`.

\- Para distribuir la APK y utilizar el backend sin USB, es necesario disponer de un backend HTTPS accesible desde el teléfono y con un certificado de confianza.

\- No desactivar la validación de certificados ni permitir tráfico HTTP sin cifrar para resolver problemas de conectividad.



\## 8. Pruebas realizadas



\- APK release compilada, firmada, verificada e instalada en el emulador.

\- APK debug probada en Samsung Galaxy A40, Android 11.

\- Catálogo, autenticación, favoritos, carrito, pedidos y navegación móvil verificados.

\- Regresión web HTTPS comprobada.



Las pruebas funcionales en móvil físico se realizaron con la \*\*APK debug\*\* y el backend local conectado por USB. No equivalen a una prueba de la APK release con un backend público.
