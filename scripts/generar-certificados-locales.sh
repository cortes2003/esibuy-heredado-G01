#!/usr/bin/env bash
# HU-16: CA y certificado locales; nunca instalar confianza automaticamente.
set -euo pipefail
umask 077
: "${ESIBUY_SSL_PASSWORD:?Define ESIBUY_SSL_PASSWORD antes de ejecutar el script}"
openssl_bin="${OPENSSL_BIN:-openssl}"
cert_dir="${1:-.certs}"
if [ -e "$cert_dir" ]; then
  echo 'El destino ya existe; no se sobrescriben certificados.' >&2
  exit 1
fi
mkdir -p "$cert_dir"
"$openssl_bin" req -x509 -newkey rsa:3072 -nodes -days 365 -sha256 \
  -subj '/CN=ESIBuy CA local' -keyout "$cert_dir/ca.key" -out "$cert_dir/ca.crt" \
  -addext 'basicConstraints=critical,CA:TRUE' -addext 'keyUsage=critical,keyCertSign,cRLSign'
"$openssl_bin" req -new -newkey rsa:3072 -nodes -sha256 \
  -subj '/CN=localhost' -keyout "$cert_dir/localhost.key" -out "$cert_dir/localhost.csr"
cat > "$cert_dir/extensiones.cnf" <<'CONFIG'
basicConstraints=critical,CA:FALSE
keyUsage=critical,digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth
subjectAltName=DNS:localhost,IP:127.0.0.1,IP:::1
CONFIG
"$openssl_bin" x509 -req -in "$cert_dir/localhost.csr" -CA "$cert_dir/ca.crt" \
  -CAkey "$cert_dir/ca.key" -CAcreateserial -days 90 -sha256 \
  -extfile "$cert_dir/extensiones.cnf" -out "$cert_dir/localhost.crt"
"$openssl_bin" pkcs12 -export -name esibuy -in "$cert_dir/localhost.crt" \
  -inkey "$cert_dir/localhost.key" -certfile "$cert_dir/ca.crt" \
  -out "$cert_dir/esibuy.p12" -passout env:ESIBUY_SSL_PASSWORD
"$openssl_bin" verify -CAfile "$cert_dir/ca.crt" "$cert_dir/localhost.crt"
echo 'Certificados creados. Instala solo ca.crt en el llavero de confianza de tu Mac.'
