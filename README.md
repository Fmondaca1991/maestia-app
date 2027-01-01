# Maestría

App Android personal para llevar tu inventario de Warframe, calcular tu rango de maestría y saber qué farmear. Funciona sin conexión, sin cuentas y sin publicidad. Usa internet solo para descargar el catálogo de objetos.

No está afiliada a Digital Extremes. Warframe es una marca de su dueño.

## Instalar

Necesitas Android 8 o posterior.

1. En el teléfono, abre [Releases](https://github.com/Fmondaca1991/maestia-app/releases/latest) y descarga `maestria-<versión>.apk`.
2. Abre el archivo. La primera vez, Android pide permitir que el navegador instale apps.
3. Si Play Protect avisa que no conoce la app, elige instalar de todos modos.

Para actualizar, repite los mismos pasos: la versión nueva se instala encima y conserva tus datos.

### Si vienes de una APK de prueba

Las APK de prueba (`maestria-debug`) son otra app para Android y no comparten datos con la publicada.

1. En la app de prueba: Ajustes, Exportar respaldo.
2. Instala la versión publicada y ábrela.
3. Ajustes, Importar archivo, y elige Reemplazar.
4. Revisa tu rango, vuelve a poner los widgets y desinstala la de prueba.

## Usar

- **Resumen:** tu rango, cuánto falta para el siguiente y las mejores zonas para farmear.
- **Listos, Piezas y Faltan:** tus objetos según su estado, con filtros por tipo y ubicación.
- **Farmear:** zonas ordenadas por cuántos objetos pendientes puedes avanzar.
- **Widgets:** "Mi rango", "Por subir" y "Buscador". Mantén presionada la pantalla de inicio y elige Widgets.

La app parte en rango 0 y lo calcula con lo que marcas. En Ajustes puedes sumar los puntos del mapa estelar, uniones, Camino de Acero e intrínsecos.

### Respaldo

Tus datos están solo en el teléfono. Exporta un respaldo desde Ajustes de vez en cuando, y siempre antes de desinstalar. [`ejemplos/carga-inicial.json`](ejemplos/carga-inicial.json) muestra cómo escribir un archivo a mano para la primera carga.

### Objetos nuevos

La app busca un catálogo nuevo una vez por semana. También puedes usar Ajustes, Actualizar ahora. Los objetos nuevos quedan marcados como "Nuevo" y tu progreso no cambia. Si la descarga falla o llega dañada, sigue el catálogo que tenías.

Si algo salió hoy y todavía no aparece, usa Agregar un objeto a mano. Cuando llegue al catálogo, la app ofrece unirlos.

## Publicar una versión

Hace falta una sola vez crear estos secretos en Settings, Secrets and variables, Actions: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`.

1. En GitHub, abre Actions, elige **Versión** y toca **Run workflow**.
2. Deja la rama `main`, escribe un número como `1.0.0` y confirma.
3. Al terminar, la APK firmada queda en Releases.

El workflow corre las pruebas, firma la APK y comprueba que la firma sea la tuya y la misma de la versión anterior. Si algo no calza, no publica nada.

**Guarda una copia del archivo de firma y sus claves fuera de GitHub.** GitHub no deja volver a leer los secretos. Si los pierdes, las versiones nuevas no se podrán instalar sobre la anterior. Nunca los subas al repositorio.

## Actualización del catálogo

El workflow **Catálogo** corre los lunes y también a mano. Descarga [`@wfcd/items`](https://www.npmjs.com/package/@wfcd/items), genera `catalogo.json`, lo valida y lo guarda en `main` solo si cambió.

Si el catálogo nuevo perdió objetos o lugares, el workflow falla y queda el anterior. También se detiene si una pieza cambió de nombre, porque lo que marcaste en ella dejaría de verse. Revisa el mensaje y, si está bien, córrelo a mano con la opción para aceptarlo.

GitHub pausa los workflows programados de un repositorio público tras 60 días sin actividad. Si pasa, vuelve a activarlo en Actions.

## Compilar

Necesitas JDK 21 y el SDK de Android (`ANDROID_HOME`).

```bash
./gradlew test lint assembleDebug
```

La APK queda en `app/build/outputs/apk/debug/`. Las reglas del proyecto están en [`ENCARGO.md`](ENCARGO.md).
