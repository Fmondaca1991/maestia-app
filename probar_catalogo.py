"""Pruebas de generar_catalogo.py y validar_catalogo.py.  Uso: python3 probar_catalogo.py

Con la variable PAQUETE (carpeta package/ de @wfcd/items) prueba tambien el generador con datos reales.
"""
import copy, json, os, shutil, subprocess, sys, tempfile, unittest

from validar_catalogo import Invalido, validar

RAIZ = os.path.dirname(os.path.abspath(__file__))
with open(os.path.join(RAIZ, 'catalogo.json'), encoding='utf-8') as f:
    ACTUAL = json.load(f)


class Validador(unittest.TestCase):
    def setUp(self):
        self.nuevo = copy.deepcopy(ACTUAL)
        self.nuevo['version'] += 1

    def rechaza(self, texto):
        with self.assertRaisesRegex(Invalido, texto):
            validar(ACTUAL, self.nuevo)

    def test_sin_cambios(self):
        self.assertEqual('Sin cambios.', validar(ACTUAL, copy.deepcopy(ACTUAL)))

    def test_acepta_objetos_nuevos(self):
        self.nuevo['objetos'].append({**copy.deepcopy(ACTUAL['objetos'][0]), 'id': '/nuevo', 'nombre': 'Zeta'})
        self.assertIn('Objetos nuevos (1): Zeta', validar(ACTUAL, self.nuevo))

    def test_rechaza_si_una_pieza_perdio_el_campo_lugares(self):
        del self.nuevo['objetos'][5]['piezas'][0]['lugares']
        self.rechaza('perdio el campo "lugares"')

    def test_rechaza_si_los_lugares_quedan_vacios(self):
        for o in self.nuevo['objetos'][:200]:
            for p in o['piezas']:
                p['lugares'] = []
        self.rechaza('"lugares" bajan')

    def test_rechaza_un_lugar_mal_formado(self):
        pieza = next(p for o in self.nuevo['objetos'] for p in o['piezas'] if p['lugares'])
        pieza['lugares'][0]['tipo'] = 'inventado'
        self.rechaza('lugar invalido')

    def test_rechaza_perder_objetos_o_repetir_ids(self):
        ultimo = self.nuevo['objetos'].pop()
        self.rechaza('se perdieron objetos')
        self.nuevo['objetos'] += [ultimo, ultimo]
        self.rechaza('id repetido')

    def test_rechaza_una_version_que_no_sube(self):
        self.nuevo['version'] = ACTUAL['version']
        self.nuevo['fecha'] = 'otra'
        self.rechaza('la version pasa')

    def test_una_pieza_con_otro_nombre_necesita_permiso(self):
        self.nuevo['objetos'][0]['piezas'][0]['nombre'] = 'Otra'
        self.rechaza('cambian de nombre')
        self.assertIn('Piezas que', validar(ACTUAL, self.nuevo, aceptar_piezas=True))


@unittest.skipUnless(os.environ.get('PAQUETE'), 'falta la variable PAQUETE')
class Generador(unittest.TestCase):
    def setUp(self):
        self.carpeta = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.carpeta)
        self.paquete = os.path.join(self.carpeta, 'package')
        shutil.copytree(os.path.join(os.environ['PAQUETE'], 'data', 'json'), os.path.join(self.paquete, 'data', 'json'))
        shutil.copy(os.path.join(os.environ['PAQUETE'], 'package.json'), self.paquete)
        self.salida = os.path.join(self.carpeta, 'catalogo.json')
        shutil.copy(os.path.join(RAIZ, 'catalogo.json'), self.salida)
        self.generar()
        self.base = self.leer(self.salida)

    def generar(self):
        return subprocess.run([sys.executable, '-I', os.path.join(RAIZ, 'generar_catalogo.py'), self.paquete, self.salida],
                              capture_output=True, text=True)

    def leer(self, ruta):
        with open(ruta, encoding='utf-8') as f:
            return json.load(f)

    def cambiar(self, archivo, cambio):
        ruta = os.path.join(self.paquete, 'data', 'json', archivo)
        datos = self.leer(ruta)
        datos = cambio(datos) or datos
        with open(ruta, 'w', encoding='utf-8') as f:
            json.dump(datos, f)

    def test_repetir_no_cambia_nada(self):
        self.assertIn('Sin cambios', self.generar().stdout)
        self.assertEqual(self.base, self.leer(self.salida))

    def test_un_arma_nueva_llega_con_lugares(self):
        def agregar(armas):
            modelo = next(a for a in armas if a['name'] == 'Braton Prime')
            armas.append({**modelo, 'name': 'Zeta Prime', 'uniqueName': '/Lotus/Prueba/Zeta'})
        self.cambiar('Primary.json', agregar)
        self.assertIn('Zeta Prime', self.generar().stdout)
        nuevo = self.leer(self.salida)
        self.assertIn('Objetos nuevos (1): Zeta Prime', validar(self.base, nuevo))
        zeta = next(o for o in nuevo['objetos'] if o['nombre'] == 'Zeta Prime')
        self.assertTrue(all(p['lugares'] for p in zeta['piezas']))

    def test_un_objeto_que_la_fuente_quita_se_conserva(self):
        self.cambiar('Primary.json', lambda armas: [a for a in armas if a['name'] != 'Braton Prime'])
        self.generar()
        nuevo = self.leer(self.salida)
        self.assertEqual(len(self.base['objetos']), len(nuevo['objetos']))
        validar(self.base, nuevo)

    def test_si_la_fuente_pierde_los_lugares_no_se_publica(self):
        def sin_lugares(componentes):
            for c in componentes:
                c.pop('drops', None)
        self.cambiar('Components.json', sin_lugares)
        self.generar()
        with self.assertRaises(Invalido):
            validar(self.base, self.leer(self.salida))


if __name__ == '__main__':
    unittest.main()
