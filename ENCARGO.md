# Encargo: app Android de maestría para Warframe, con widget

Construye una app Android nativa, de uso personal, que lleve mi inventario de Warframe, calcule mi rango de maestría y tenga un widget en la pantalla de inicio. Se compila en GitHub Actions y la instalo como APK, sin Google Play. Después de instalada no debe depender de Claude ni de ningún servicio de pago.

Interfaz, textos y README en español de Chile. Los nombres de objetos quedan en inglés, como en el catálogo.

## Archivos que ya están en el repositorio

- `catalogo.json`: 825 objetos con piezas, lugar de obtención, puntos por rango y rango máximo.
- `generar_catalogo.py`: crea o actualiza `catalogo.json` desde el paquete npm público `@wfcd/items`. Ya está probado. Conserva los objetos que la fuente deje de traer y no guarda nada si el total cae más de 10 %.

Forma de cada objeto:

```json
{"id": "/Lotus/...", "nombre": "Aklex", "grupo": "Secundarias", "puntosPorRango": 100, "rangoMax": 30,
 "maestriaRequerida": 4, "prime": false, "obtenible": true,
 "piezas": [{"nombre": "Plano", "cantidad": 1, "donde": "Mercado, 20.000 cr"},
            {"nombre": "Lex", "cantidad": 2, "donde": "Arma aparte: súbela antes", "objetoId": "/Lotus/..."}]}
```

El `id` es la clave de todo lo que guarda la app. Nunca uses el nombre ni la posición como clave.

## Tecnología

- Kotlin, Jetpack Compose con Material 3, Jetpack Glance para el widget, Room, WorkManager y kotlinx.serialization.
- `minSdk` 26 y `targetSdk` estable más reciente. Paquete: `cl.maestria.app`.
- Funciona sin conexión. El permiso de internet se usa solo para bajar el catálogo.
- Sin cuentas, publicidad, analítica ni claves en el código.
- No uses logos, imágenes ni ilustraciones del juego. Ícono y diseño propios.

## Reglas de cálculo

Pon estas reglas en un módulo de Kotlin puro, sin dependencias de Android, con pruebas unitarias.

- Puntos necesarios para el rango `r`: `2500 * r²` hasta el 30, y `2250000 + 147500 * (r - 30)` desde ahí.
- Los rangos sobre 30 se muestran como L1, L2, etc.
- Puntos de un objeto: `rangoAlcanzado * puntosPorRango`, con tope en `rangoMax`.
- Puntos totales = suma de todos los objetos + puntos extra (mapa estelar, uniones, Camino de Acero e intrínsecos).
- **La app parte vacía, en rango 0.** El rango nunca se escribe a mano: siempre se calcula.
- Proyección: puntos totales si todo lo que tengo sin masterizar llega a su rango máximo.
- Objetos que faltan para el siguiente rango: ordena los míos sin masterizar por puntos pendientes, de mayor a menor, y cuenta cuántos bastan. Si no alcanzan, informa cuántas armas de 3.000 puntos faltan además.

| Puntos | Rango |
|---|---|
| 0 y 2.499 | 0 |
| 2.500 y 9.999 | 1 |
| 10.000 | 2 |
| 2.102.499 | 28 |
| 2.102.500 y 2.249.999 | 29 |
| 2.250.000 y 2.397.499 | 30 |
| 2.397.500 | L1 |

## Estados de un objeto

1. **Falta:** no lo tengo.
2. **En piezas:** tengo algunas piezas marcadas, con su cantidad.
3. **Listo para subir:** lo tengo y su rango es menor al máximo.
4. **Masterizado:** llegó a su rango máximo.

Un objeto de rango 40 que está en 30 sigue sin masterizar y muestra los puntos que le quedan. Vender un objeto no quita su maestría: lo que tengo hoy y el rango alcanzado son datos separados.

## Pantallas

1. **Resumen:** rango actual, barra hacia el siguiente en dos tonos (lo ganado y lo que sumaría mi equipo), puntos que faltan, objetos que me faltan por subir y rango al que llegaría subiendo todo.
2. **Listos para subir:** ordenados por puntos pendientes. Permite cambiar el rango o marcar como masterizado.
3. **Piezas:** objetos incompletos, con lo que tengo y lo que falta.
4. **Faltan:** por grupo, con buscador y filtros por prime y maestría requerida. Los objetos con `obtenible: false` quedan ocultos por defecto.
5. **Detalle:** piezas con casilla y cantidad, dónde conseguir cada una, rango, estado y enlace a `https://wiki.warframe.com/w/<nombre>`. Si `donde` dice "Ver en la wiki", destaca ese enlace. Si una pieza es otra arma, abre su detalle.
6. **Ajustes:** puntos extra, importar, exportar, actualizar catálogo y versión.

Toda acción que cambie datos se puede deshacer. El buscador ignora tildes y mayúsculas.

## Porcentaje, filtros y dónde farmear

- Resumen y "Mi rango" muestran el avance como "Rango 30 + 76 % para Legendario 1", redondeado hacia abajo y sin llegar a 100 % antes de subir. Los puntos exactos se ven al tocar el avance, en Resumen.
- Listos, Piezas, Faltan y el buscador se filtran por tipo de equipamiento y por ubicación, con varios valores a la vez. Cada opción muestra su cantidad y la selección se recuerda.
- "Dónde farmear" ordena las zonas por cuántos objetos pendientes distintos puedo avanzar ahí. Cuenta solo piezas que me faltan de objetos que no tengo ni he masterizado, y marca los que se completan con una sola.
- Mercado y Dojo del clan no se recomiendan: van en "Comprar o investigar", debajo de las zonas para jugar. En Resumen tienen su propia línea, solo si hay pendientes.
- Bóveda y eventos tampoco se recomiendan: van aparte, al final. Las reliquias son una sola recomendación, separada por era al abrirla.
- Resumen muestra las 3 mejores zonas. Al marcar una pieza como obtenida, la app avisa si quedan más pendientes en esa zona.

Cada pieza del catálogo trae `lugares`, una lista de `{zona, tipo, detalles}` que puede venir vacía. Tipos: mision, contrato, vendedor, reliquia, boveda, enemigo, dojo, evento y otro.

## Widgets

Tres widgets, todos con tema claro y oscuro. Al cambiar un dato en la app, en el buscador o en un widget, se actualiza todo, y también tras reiniciar el teléfono.

- **Mi rango**, redimensionable: rango actual, barra en dos tonos (lo ganado y lo que sumaría mi equipo), porcentaje hacia el siguiente rango ("Rango 30 + 76 % para Legendario 1"), objetos que faltan, y rango proyectado si hay espacio.
- **Por subir**, redimensionable: lista desplazable ordenada por puntos pendientes, con botón para marcar como masterizado y opción de deshacer. Al agregarlo se elige un grupo (todos, warframes, primarias, etc.) y puede haber varias copias con filtros distintos. Tocar un objeto abre su detalle.
- **Buscador**: una barra de una fila. Al tocarla abre un buscador rápido a pantalla completa, con el teclado abierto y el cursor listo. Atrás vuelve a la pantalla de inicio.

El buscador rápido:

- Busca mientras escribo, sin distinguir tildes ni mayúsculas, por nombre del objeto, pieza o lugar donde se consigue.
- Cada resultado muestra su estado y cuántas piezas tengo, por ejemplo 2/4.
- Al tocarlo se despliega ahí mismo: piezas que tengo, piezas que faltan y dónde conseguir cada una.
- Cada pieza se puede marcar como obtenida, con su cantidad si pide más de una, y deshacer.
- Si completo todas las piezas, ofrece marcar el objeto como "Lo tengo".
- Si busco por lugar, muestra primero las piezas que me faltan de ahí.
- Con la búsqueda vacía, muestra los objetos en piezas más cerca de completarse.

## Carga inicial y respaldo

La app importa un JSON desde el selector de archivos de Android:

```json
{"formato": 1,
 "puntosExtra": 0,
 "puntosTotales": null,
 "masterizados": ["Rhino", "Braton Prime"],
 "enProgreso": [{"nombre": "Kuva Bramma", "rango": 30}],
 "piezas": [{"nombre": "Rhino Prime", "tengo": [{"pieza": "Chasis", "cantidad": 1}]}]}
```

- Si viene `puntosTotales`, calcula `puntosExtra` como ese total menos los puntos del equipo. Si el resultado es negativo, avisa y no lo apliques.
- Busca por nombre sin distinguir tildes ni mayúsculas. Acepta también `id`.
- Antes de aplicar muestra un resumen: cuántos reconoció, cuáles no y el rango resultante. Deja elegir entre combinar o reemplazar.
- La importación es todo o nada: si falla, los datos quedan como estaban.
- Exportar crea un respaldo completo que se pueda importar en otro teléfono sin perder nada.
- Agrega `ejemplos/carga-inicial.json` con datos ficticios.

## Armas nuevas: actualización del catálogo

1. **En GitHub:** un workflow semanal, que también se pueda lanzar a mano, baja `@wfcd/items` con `npm pack`, lo descomprime sin ejecutar sus scripts, corre `generar_catalogo.py`, valida el resultado y guarda `catalogo.json` solo si cambió.
2. **En la app:** la APK incluye una copia del catálogo. WorkManager revisa una vez por semana, y hay un botón "Actualizar ahora". Descarga desde `https://raw.githubusercontent.com/<usuario>/<repo>/main/catalogo.json`, con usuario y repositorio definidos al compilar.
3. Acepta el archivo solo si se lee completo, su `version` es mayor y no trae ids repetidos. Si algo falla, conserva el catálogo anterior.
4. Actualizar el catálogo nunca borra ni cambia mi progreso. Avisa cuántos objetos nuevos hay y márcalos como "Nuevo".
5. Como respaldo, permite agregar un objeto a mano. Si después aparece en el catálogo con el mismo nombre, ofrece unirlos.

## GitHub Actions

- **Pruebas:** en cada pull request, corre las pruebas, lint y compila una APK de depuración.
- **Versión:** al lanzarlo a mano, compila la APK firmada y la publica en Releases. `versionCode` debe subir siempre.
- La firma usa estos secretos, que yo creo: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`. Nunca los imprimas. Si falta alguno, el workflow termina con un mensaje claro.
- Usa siempre la misma firma, para actualizar la app sin perder datos.
- Agrega `*.jks`, `*.keystore`, `clave.txt` y `respaldo*.json` a `.gitignore`.

## Forma de trabajo

Trabaja en este orden, con un pull request por etapa, y espera mi visto bueno antes de seguir:

1. Proyecto base, reglas de cálculo con pruebas, catálogo y workflow de pruebas.
2. Base de datos, pantallas, importar y exportar.
3. Widgets y buscador rápido.
4. Actualización del catálogo, workflow de versión y README con instalación.

En la primera etapa agrega un `CLAUDE.md` breve con los comandos y las reglas de este encargo. Si el SDK de Android no se puede instalar en tu entorno, dilo y usa GitHub Actions para compilar. No digas que algo compila o funciona si no lo comprobaste: indica qué probaste y qué debo probar yo en el teléfono.

## Se da por terminado cuando

- Una instalación nueva muestra rango 0 y el cálculo cumple la tabla de arriba.
- Al importar el ejemplo, el rango sale solo de los datos.
- Exportar, reinstalar e importar deja todo igual.
- La app funciona en modo avión.
- Un catálogo nuevo agrega objetos sin tocar mi progreso, y uno dañado se rechaza.
- Los widgets cambian al masterizar un objeto desde la app y desde el propio widget.
- Una versión nueva se instala sobre la anterior conservando los datos.
