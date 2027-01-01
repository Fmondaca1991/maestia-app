#!/usr/bin/env bash
# Prueba firmar.sh con firmas desechables. Uso: probar_firma.sh <sin-firmar.apk> <versionCode> <versionName>
set -euo pipefail

apk=$1
export VERSION_CODE=$2 VERSION_NAME=$3
firmar=$(dirname "$0")/firmar.sh
carpeta=$(mktemp -d)
trap 'rm -rf "$carpeta"' EXIT

export KEYSTORE_PASSWORD=clave-almacen-de-prueba KEY_PASSWORD=clave-almacen-de-prueba KEY_ALIAS=alias-de-prueba
crear() {
  keytool -genkeypair -keystore "$carpeta/$1" -storepass:env KEYSTORE_PASSWORD -alias "$KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 2 -dname "CN=Prueba $1" >/dev/null 2>&1
}
crear una
crear otra
KEYSTORE_BASE64=$(base64 "$carpeta/una")
export KEYSTORE_BASE64
otra=$(base64 -w0 "$carpeta/otra")

# Ningún mensaje puede mostrar un secreto.
sin_secretos() {
  local secreto
  for secreto in "$KEYSTORE_PASSWORD" "$KEY_ALIAS" "$(head -c 60 <<<"$KEYSTORE_BASE64")"; do
    if grep -qF -- "$secreto" "$carpeta/mensajes"; then
      echo "Se mostró un secreto en: $1"
      exit 1
    fi
  done
}
acepta() {
  local caso=$1
  shift
  env "$@" >"$carpeta/mensajes" 2>&1 || { echo "FALLA: $caso"; cat "$carpeta/mensajes"; exit 1; }
  sin_secretos "$caso"
  echo "bien: $caso"
}
rechaza() {
  local caso=$1 texto=$2
  shift 2
  rm -f "$carpeta/no.apk"
  if env "$@" >"$carpeta/mensajes" 2>&1; then echo "FALLA, no lo rechazó: $caso"; exit 1; fi
  grep -qF -- "$texto" "$carpeta/mensajes" || { echo "FALLA, otro mensaje: $caso"; cat "$carpeta/mensajes"; exit 1; }
  [ ! -e "$carpeta/no.apk" ] || { echo "FALLA, dejó una APK: $caso"; exit 1; }
  sin_secretos "$caso"
  echo "bien: $caso"
}

acepta "firma y comprueba" "$firmar" "$apk" "$carpeta/buena.apk"
no=$carpeta/no.apk
rechaza "falta un secreto" "Falta el secreto KEY_ALIAS" KEY_ALIAS= "$firmar" "$apk" "$no"
rechaza "base64 dañado" "base64" KEYSTORE_BASE64=%%% "$firmar" "$apk" "$no"
rechaza "clave del archivo equivocada" "KEYSTORE_PASSWORD" KEYSTORE_PASSWORD=equivocada "$firmar" "$apk" "$no"
rechaza "alias equivocado" "KEY_ALIAS" KEY_ALIAS=equivocado "$firmar" "$apk" "$no"
rechaza "clave equivocada" "KEY_PASSWORD" KEY_PASSWORD=equivocada "$firmar" "$apk" "$no"
rechaza "versión distinta" "versionCode de la APK" VERSION_CODE=999999 "$firmar" "$apk" "$no"
rechaza "mismo versionCode que la anterior" "no es mayor" "$firmar" "$apk" "$no" "$carpeta/buena.apk"
rechaza "firma distinta a la anterior" "distinta a la de la versión anterior" KEYSTORE_BASE64="$otra" \
  "$firmar" "$apk" "$no" "$carpeta/buena.apk"
