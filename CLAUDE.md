# Maestría

App Android personal de maestría para Warframe. El encargo completo está en `ENCARGO.md`; léelo antes de cambiar algo.

## Comandos

```bash
./gradlew test lint assembleDebug                          # lo mismo que corre el workflow de pruebas
./gradlew :nucleo:test                                     # solo reglas de cálculo y catálogo
./gradlew :nucleo:test --tests "cl.maestria.nucleo.RangosTest"
```

Necesita JDK 21 y el SDK de Android (`ANDROID_HOME`); Gradle baja solo la plataforma que falte. La APK queda en `app/build/outputs/apk/debug/`.

## Estructura

- `nucleo/`: Kotlin puro, sin Android. Reglas de cálculo, estados y lectura del catálogo. Todo cambio aquí lleva prueba.
- `app/`: Compose y Material 3. La compilación copia `catalogo.json` de la raíz a la APK; no lo dupliques a mano.
- `generar_catalogo.py`: genera `catalogo.json`. No edites el JSON a mano.

## Reglas

- El `id` del catálogo es la clave de todo lo que se guarda. Nunca el nombre ni la posición.
- El rango siempre se calcula, nunca se escribe. Una instalación nueva muestra rango 0.
- "Lo tengo" y "rango alcanzado" son datos separados: vender no quita maestría.
- Actualizar el catálogo nunca borra ni cambia el progreso. Importar es todo o nada.
- Toda acción que cambie datos se puede deshacer.
- Funciona sin conexión. Internet solo para bajar el catálogo. Sin cuentas, publicidad, analítica ni claves en el código.
- Sin logos ni imágenes del juego.
- Textos en español de Chile, en `strings.xml`. Los nombres de objetos quedan en inglés.
- Nunca subas ni imprimas firmas, claves ni respaldos personales.

## Forma de trabajo

- Un pull request por etapa (lista en `ENCARGO.md`) y esperar el visto bueno antes de la siguiente.
- No decir que algo funciona sin haberlo comprobado: indicar qué se probó y qué falta probar en el teléfono.

## Cuidado con

- Chroma, Pride y Wrath tienen dos piezas con el mismo nombre: el nombre de la pieza no basta para identificarla dentro del objeto.
