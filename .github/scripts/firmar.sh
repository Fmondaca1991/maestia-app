#!/usr/bin/env bash
# Firma la APK y comprueba el resultado. Si algo no calza, termina con error y no deja ninguna APK de salida.
#
# Uso: firmar.sh <sin-firmar.apk> <salida.apk> [apk-de-la-version-anterior]
# Variables: KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD, VERSION_CODE, VERSION_NAME y ANDROID_HOME.
#
# Los mensajes de keytool y apksigner se ocultan, porque pueden nombrar el alias o la ruta de la firma.
set -euo pipefail

fallar() {
  echo "::error::$1"
  exit 1
}

entrada=$1 salida=$2 anterior=${3:-}
herramientas=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)

for nombre in KEYSTORE_BASE64 KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD; do
  [ -n "${!nombre:-}" ] || fallar "Falta el secreto $nombre."
done

umask 077
temporal=$(mktemp -d)
trap 'rm -rf "$temporal"' EXIT
firma=$temporal/firma

printf '%s' "$KEYSTORE_BASE64" | tr -d '[:space:]' | base64 -d >"$firma" 2>/dev/null ||
  fallar "KEYSTORE_BASE64 no es un texto base64 válido."
keytool -list -keystore "$firma" -storepass:env KEYSTORE_PASSWORD >/dev/null 2>&1 ||
  fallar "No se pudo abrir el archivo de firma: revisa KEYSTORE_BASE64 y KEYSTORE_PASSWORD."
keytool -exportcert -keystore "$firma" -storepass:env KEYSTORE_PASSWORD -alias "$KEY_ALIAS" >"$temporal/certificado" 2>/dev/null ||
  fallar "El archivo de firma no tiene la clave indicada en KEY_ALIAS."
esperada=$(sha256sum "$temporal/certificado" | cut -d' ' -f1)

"$herramientas/zipalign" -P 16 -f 4 "$entrada" "$temporal/alineada.apk" >/dev/null || fallar "No se pudo alinear la APK."
"$herramientas/apksigner" sign --ks "$firma" --ks-pass env:KEYSTORE_PASSWORD --ks-key-alias "$KEY_ALIAS" \
  --key-pass env:KEY_PASSWORD --v4-signing-enabled false --out "$temporal/firmada.apk" "$temporal/alineada.apk" >/dev/null 2>&1 ||
  fallar "No se pudo firmar la APK: revisa KEY_PASSWORD."

# Huella SHA-256 del certificado de una APK. Falla si la firma no es válida o hay más de un firmante.
huella() {
  local detalle
  detalle=$("$herramientas/apksigner" verify --print-certs "$1" 2>/dev/null) || return 1
  detalle=$(grep -oP 'certificate SHA-256 digest: \K[0-9a-f]{64}' <<<"$detalle" | sort -u)
  [ "$(wc -l <<<"$detalle")" = 1 ] && [ -n "$detalle" ] && echo "$detalle"
}
dato() { "$herramientas/aapt2" dump badging "$1" | grep -oP "^package:.* $2='\K[^']*"; }

real=$(huella "$temporal/firmada.apk") || fallar "La firma de la APK no es válida."
[ "$real" = "$esperada" ] || fallar "La APK no quedó firmada con tu clave."
"$herramientas/zipalign" -c -P 16 4 "$temporal/firmada.apk" >/dev/null || fallar "La APK firmada quedó mal alineada."
[ "$(dato "$temporal/firmada.apk" name)" = cl.maestria.app ] || fallar "La APK no es cl.maestria.app."
[ "$(dato "$temporal/firmada.apk" versionCode)" = "$VERSION_CODE" ] || fallar "El versionCode de la APK no es $VERSION_CODE."
[ "$(dato "$temporal/firmada.apk" versionName)" = "$VERSION_NAME" ] || fallar "La versión de la APK no es $VERSION_NAME."
ficha=$("$herramientas/aapt2" dump badging "$temporal/firmada.apk")
if grep -q '^application-debuggable' <<<"$ficha"; then fallar "La APK es de depuración."; fi

if [ -n "$anterior" ]; then
  previa=$(huella "$anterior") || fallar "No se pudo leer la firma de la versión anterior."
  [ "$previa" = "$real" ] ||
    fallar "La firma es distinta a la de la versión anterior: no se podría instalar encima sin perder los datos."
  [ "$VERSION_CODE" -gt "$(dato "$anterior" versionCode)" ] || fallar "El versionCode no es mayor que el de la versión anterior."
fi

mv "$temporal/firmada.apk" "$salida"
chmod 644 "$salida"
echo "Firma comprobada. Huella SHA-256 del certificado: $real"
