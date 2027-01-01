# Maestría

App Android personal de maestría para Warframe. El encargo completo está en `ENCARGO.md`; léelo antes de cambiar algo.

## Comandos

```bash
./gradlew test lint assembleDebug                          # lo mismo que corre el workflow de pruebas
./gradlew :nucleo:test                                     # solo reglas de cálculo y catálogo
./gradlew :nucleo:test --tests "cl.maestria.nucleo.RangosTest"
python3 probar_catalogo.py                                 # generador (con PAQUETE=…/package) y validación
.github/scripts/probar_firma.sh <apk sin firmar> <versionCode> <versionName>
```

Necesita JDK 21 y el SDK de Android (`ANDROID_HOME`); Gradle baja solo la plataforma que falte. La APK queda en `app/build/outputs/apk/debug/`.

## Estructura

- `nucleo/`: Kotlin puro, sin Android. Reglas de cálculo, estados, catálogo, filtros, deshacer y formato de respaldo. Todo cambio aquí lleva prueba.
- `app/`: Compose y Material 3. `datos/` tiene la base Room y el repositorio; `ui/`, las pantallas; `widget/`, los tres widgets de Glance. `BuscadorActivity` es el buscador rápido, en una tarea propia. La compilación copia `catalogo.json` de la raíz a la APK; no lo dupliques a mano.
- `ejemplos/carga-inicial.json`: datos ficticios para importar. Una prueba revisa que se reconozca completo.
- `generar_catalogo.py`: genera `catalogo.json`. No edites el JSON a mano. `validar_catalogo.py` decide si se puede publicar.
- `.github/workflows/`: `pruebas.yml` en cada pull request, `catalogo.yml` cada semana y `version.yml` a mano. La firma está en `.github/scripts/firmar.sh`.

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

- Las piezas se guardan por id de objeto y nombre de pieza, nunca por posición. Por eso `leerCatalogo` rechaza un objeto con dos piezas del mismo nombre. Una pieza prestada dice de quién es, como "Neurópticas de Volt" en Chroma.
- Todo cambio de datos pasa por `Repositorio.modificar`: una transacción que además guarda cómo deshacerlo.
- Si cambian las tablas, sube la versión de `BaseDatos`, escribe la migración y sube el esquema nuevo de `app/schemas/`. Nunca uses migración destructiva.
- El progreso de un id que no está en el catálogo se conserva y se exporta.
- `Repositorio` llama a `alCambiar` tras cada cambio, y eso actualiza los widgets. No los actualices aparte desde una pantalla.
- La lista de "Por subir" viaja completa en un mensaje al launcher con límite de tamaño: por eso `FILAS_MAXIMAS`. `WidgetTest` mide el peso.
- Los colores de `values/colors.xml` y `values-night/colors.xml` repiten los de `ui/Tema.kt`, porque los widgets los necesitan como recursos.
- El buscador solo reordena al cambiar el texto, para que marcar una pieza no mueva la fila.
- `donde` es el resumen de una pieza para mostrar; para filtrar, buscar y recomendar se usa `lugares`, que puede venir vacía.
- "Pendiente" en una zona es una pieza que me falta de un objeto que no tengo ni mastericé (`meFalta`). Solo en Listos la ubicación mira todas las piezas, porque ahí ya no falta ninguna.
- El porcentaje sale de `porcentajeHaciaSiguiente`, con enteros. No lo calcules desde la fracción de la barra: redondearía a 100 %.
- Los filtros por tipo y ubicación se guardan por lista en `FiltrosGuardados`, fuera de la base: no van en el respaldo ni se deshacen.
- El catálogo en uso sale de `CatalogoLocal`: el de la APK o el descargado, el que tenga mayor versión. Obsérvalo con `cambios`; no guardes una copia, porque puede cambiar con la app abierta.
- `revisarActualizacion` decide en la app si un catálogo descargado sirve. Uno que pierde objetos o lugares se rechaza aunque se lea bien.
- Los objetos agregados a mano van en `DatosUsuario.propios`, con id `propio/…`. Para sumar o listar usa `conPropios`, no solo los del catálogo.
- El catálogo cambia solo cada semana: una prueba no puede depender de cuántos objetos o zonas trae.
- En los workflows, los secretos llegan solo al paso que firma. No los pases a Gradle ni los pongas a nivel de trabajo.
