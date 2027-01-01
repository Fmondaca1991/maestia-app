"""Revisa un catalogo recien generado antes de publicarlo.

Uso:  python3 validar_catalogo.py <anterior.json> <nuevo.json> [--aceptar-piezas]

Termina con error si el nuevo esta danado, perdio objetos, piezas o "lugares". Si sirve, muestra un resumen.
--aceptar-piezas permite que desaparezca o cambie de nombre una pieza: lo marcado en ella dejaria de verse en la app.
Solo usa la biblioteca estandar de Python.
"""
import json, sys, unicodedata

TIPOS = {'mision', 'contrato', 'vendedor', 'reliquia', 'boveda', 'enemigo', 'dojo', 'evento', 'otro'}
CAMPOS = {'id': str, 'nombre': str, 'grupo': str, 'puntosPorRango': int, 'rangoMax': int,
          'maestriaRequerida': int, 'prime': bool, 'obtenible': bool, 'piezas': list}
MINIMO_CON_LUGARES = 0.95


class Invalido(Exception):
    pass


def normalizar(texto):
    sin_tildes = ''.join(c for c in unicodedata.normalize('NFD', texto) if not unicodedata.combining(c))
    return ' '.join(sin_tildes.lower().split())


def revisar_forma(catalogo):
    if type(catalogo.get('version')) is not int or catalogo['version'] < 1:
        raise Invalido('la version no es valida')
    if not catalogo.get('objetos'):
        raise Invalido('no trae objetos')
    vistos = set()
    for o in catalogo['objetos']:
        quien = o.get('nombre') or o.get('id')
        for campo, tipo in CAMPOS.items():
            if type(o.get(campo)) is not tipo or o[campo] == '':
                raise Invalido(f'{quien}: falta o esta mal el campo "{campo}"')
        if o['puntosPorRango'] <= 0 or o['rangoMax'] <= 0:
            raise Invalido(f'{quien}: puntos o rango maximo invalidos')
        if o['id'] in vistos:
            raise Invalido(f'id repetido: {o["id"]}')
        vistos.add(o['id'])
        if len({normalizar(p['nombre']) for p in o['piezas']}) != len(o['piezas']):
            raise Invalido(f'{quien}: tiene dos piezas con el mismo nombre')
        for p in o['piezas']:
            if type(p.get('cantidad')) is not int or p['cantidad'] <= 0:
                raise Invalido(f'{quien}: cantidad invalida en {p["nombre"]}')
            if type(p.get('lugares')) is not list:
                raise Invalido(f'{quien}: la pieza {p["nombre"]} perdio el campo "lugares"')
            for l in p['lugares']:
                if not str(l.get('zona') or '').strip() or l.get('tipo') not in TIPOS or type(l.get('detalles')) is not list:
                    raise Invalido(f'{quien}: lugar invalido en {p["nombre"]}: {l}')


def con_lugares(catalogo):
    return sum(bool(p.get('lugares')) for o in catalogo['objetos'] for p in o['piezas'])


def validar(anterior, nuevo, aceptar_piezas=False):
    """Lanza Invalido o devuelve el resumen de lo que cambio."""
    revisar_forma(nuevo)
    if nuevo == anterior:
        return 'Sin cambios.'
    if nuevo['version'] != anterior['version'] + 1:
        raise Invalido(f'la version pasa de {anterior["version"]} a {nuevo["version"]}')
    antes = {o['id']: o for o in anterior['objetos']}
    ahora = {o['id']: o for o in nuevo['objetos']}
    perdidos = [o['nombre'] for i, o in antes.items() if i not in ahora]
    if perdidos:
        raise Invalido('se perdieron objetos: ' + ', '.join(perdidos[:20]))
    a, b = con_lugares(anterior), con_lugares(nuevo)
    if b < a * MINIMO_CON_LUGARES:
        raise Invalido(f'las piezas con "lugares" bajan de {a} a {b}')
    piezas = [f'{o["nombre"]}: {p["nombre"]}' for i, o in antes.items() for p in o['piezas']
              if p['nombre'] not in {q['nombre'] for q in ahora[i]['piezas']}]
    if piezas and not aceptar_piezas:
        raise Invalido('desaparecen o cambian de nombre estas piezas, y lo marcado en ellas dejaria de verse: '
                       + ', '.join(piezas[:30]))
    nuevos = [o['nombre'] for i, o in ahora.items() if i not in antes]
    puntos = [o['nombre'] for i, o in antes.items()
              if (o['puntosPorRango'], o['rangoMax']) != (ahora[i]['puntosPorRango'], ahora[i]['rangoMax'])]
    lineas = [f'Version {nuevo["version"]}, {len(ahora)} objetos, {b} piezas con lugares. Fuente: {nuevo["fuente"]}',
              f'Objetos nuevos ({len(nuevos)}): ' + (', '.join(nuevos[:50]) or 'ninguno')]
    if puntos:
        lineas.append(f'Cambian sus puntos o rango maximo: {", ".join(puntos[:30])}')
    if piezas:
        lineas.append(f'Piezas que desaparecen o cambian de nombre: {", ".join(piezas[:30])}')
    return '\n\n'.join(lineas)


def leer(ruta):
    try:
        with open(ruta, encoding='utf-8') as f:
            return json.load(f)
    except ValueError as e:
        raise Invalido(f'no se puede leer completo ({e})')


if __name__ == '__main__':
    argumentos = [a for a in sys.argv[1:] if a != '--aceptar-piezas']
    if len(argumentos) != 2:
        raise SystemExit(__doc__)
    try:
        print(validar(leer(argumentos[0]), leer(argumentos[1]), '--aceptar-piezas' in sys.argv))
    except Invalido as e:
        raise SystemExit(f'Catalogo rechazado: {e}')
