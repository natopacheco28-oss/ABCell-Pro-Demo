"""Pruebas del facade abcell_core para Android (Chaquopy).

Corren con CPython local: importan el núcleo del proyecto y el facade de
android/python_src sobre directorios temporales.
"""
import json
import os
import sys
import tempfile
import unittest

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(REPO, "android", "python_src"))

import abcell_core  # noqa: E402
from trial_android import TrialBlocked  # noqa: E402

COMPONENTS = ["test-device", "Model", "Brand"]


class AbcellCoreTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.data_dir = os.path.join(self._tmp.name, "data")

    def tearDown(self):
        self._tmp.cleanup()

    def _init(self):
        raw = abcell_core.init(self.data_dir, COMPONENTS)
        return json.loads(raw)

    def _call(self, fn_name, *args):
        return json.loads(getattr(abcell_core, fn_name)(*args))

    def test_init_devuelve_estado_de_prueba(self):
        status = self._init()
        self.assertEqual(status["days_left"], 7)
        self.assertTrue(os.path.exists(os.path.join(self.data_dir, "trial", "trial.json")))

    def test_orden_ciclo_completo(self):
        self._init()
        folio = self._call("order_create", json.dumps({
            "cliente_nombre": "Ana", "cliente_tel": "9611234567",
            "marca": "Samsung", "modelo": "A54", "falla": "Pantalla rota",
            "costo_total": 950.0, "anticipo": 300.0,
        }))["folio"]

        orden = self._call("order_get", folio)
        self.assertEqual(orden["cliente_nombre"], "Ana")
        self.assertEqual(orden["estatus"], "Recibido")
        self.assertEqual(orden["saldo"], 650.0)

        orden = self._call("pago_registrar", folio, 200.0, "Tarjeta")
        self.assertEqual(orden["anticipo"], 500.0)
        self.assertEqual(orden["saldo"], 450.0)

        orden = self._call("order_update_detalle", folio, "Listo para entregar",
                           "Mostrador", "", False, "Efectivo")
        self.assertEqual(orden["estatus"], "Listo para entregar")

        orden = self._call("order_update_detalle", folio, "Entregado",
                           "Mostrador", "", True, "Efectivo")
        self.assertEqual(orden["saldo"], 0.0)

        lista = self._call("orders_list", "", "Todos", "Todas")
        self.assertEqual(len(lista), 1)
        self.assertTrue(self._call("order_delete", folio)["ok"])

    def test_dashboard_y_reportes(self):
        self._init()
        self._call("order_create", json.dumps({
            "cliente_nombre": "Beto", "cliente_tel": "9610000000",
            "marca": "iPhone", "modelo": "13", "falla": "Batería",
            "costo_repuesto": 100.0, "costo_total": 650.0,
        }))
        metrics = self._call("dashboard")
        self.assertEqual(metrics["activas"], 1)
        reporte = self._call("reporte_financiero")
        self.assertIn("por_categoria", reporte)

    def test_inventario(self):
        self._init()
        pid = self._call("inventario_guardar", json.dumps({
            "nombre": "Pantalla A54", "codigo": "P-01", "stock": 5,
            "stock_minimo": 2, "costo_compra": 200.0, "precio_venta": 400.0,
        }))["id"]
        prod = self._call("inventario_ajustar", pid, -4)
        self.assertEqual(prod["stock"], 1)
        self.assertEqual(prod["stock"] <= prod["stock_minimo"], True)
        resumen = self._call("inventario_resumen")
        self.assertEqual(resumen["stock_bajo"], 1)
        self.assertEqual(resumen["total_unidades"], 1)

    def test_catalogo_y_ubicaciones(self):
        self._init()
        sid = self._call("catalogo_guardar", json.dumps({
            "categoria": "Celulares", "nombre": "Cambio de pantalla",
            "precio": 950.0,
        }))["id"]
        self.assertTrue(self._call("catalogo_actualizar", sid, json.dumps(
            {"categoria": "Celulares", "nombre": "Pantalla completa",
             "precio": 1100.0}))["ok"])
        self.assertTrue(self._call("catalogo_eliminar", sid)["ok"])
        self._call("ubicacion_guardar", "Estante Z", "Estante", "Nuevo")
        ubs = self._call("ubicaciones_listar")
        self.assertIn("Estante Z", [u["nombre"] for u in ubs])

    def test_configuracion_taller(self):
        self._init()
        cfg = self._call("config_save_taller", "Taller ABC", "9615554444",
                         "Calle 1", "", "30 días")
        self.assertEqual(cfg["identidad"]["nombre_establecimiento"], "Taller ABC")
        self.assertEqual(cfg["contacto"]["telefono"], "9615554444")

    def test_whatsapp_mensaje(self):
        self._init()
        folio = self._call("order_create", json.dumps({
            "cliente_nombre": "Ana", "cliente_tel": "9611234567",
            "marca": "Samsung", "modelo": "A54", "falla": "Pantalla rota",
            "costo_total": 950.0,
        }))["folio"]
        wa = self._call("wa_mensaje", "recibido", folio)
        self.assertEqual(wa["telefono"], "9611234567")
        self.assertIn("wa.me", wa["url"])
        self.assertIn("Ana", wa["mensaje"])
        notas = self._call("wa_notificaciones")
        self.assertEqual(len(notas), 1)

    def test_trial_vencido_bloquea_init(self):
        self._init()
        # Simular que ya pasó la prueba: re-iniciar con el reloj avanzado.
        import trial_android
        path = os.path.join(self.data_dir, "trial", "trial.json")
        with open(path, encoding="utf-8") as fh:
            payload = json.loads(fh.read())
        payload["record"]["started_at"] -= 8 * 86400
        payload["record"]["last_seen"] -= 8 * 86400
        from trial_android import encode_record
        path_obj = __import__("pathlib").Path(path)
        path_obj.write_text(encode_record(payload["record"]), encoding="utf-8")
        with self.assertRaises(TrialBlocked):
            abcell_core.init(self.data_dir, COMPONENTS)

    def test_otro_dispositivo_bloquea_init(self):
        self._init()
        with self.assertRaises(TrialBlocked):
            abcell_core.init(self.data_dir, ["otro-device", "X", "Y"])

    def test_respaldo_sp_evita_reinicio(self):
        self._init()
        trial_path = os.path.join(self.data_dir, "trial", "trial.json")
        enroll_path = os.path.join(self.data_dir, "trial", "enrollment.json")
        # Ambos archivos locales borrados, pero quedan las copias de
        # SharedPreferences: la prueba no se reinicia.
        sp_trial = open(trial_path, encoding="utf-8").read()
        sp_enroll = open(enroll_path, encoding="utf-8").read()
        os.unlink(trial_path)
        os.unlink(enroll_path)
        status = json.loads(abcell_core.init(self.data_dir, COMPONENTS,
                                             sp_trial, sp_enroll))
        self.assertEqual(status["days_left"], 7)
        self.assertTrue(os.path.exists(trial_path))

    def test_sin_registros_y_con_db_bloquea(self):
        self._init()
        trial_dir = os.path.join(self.data_dir, "trial")
        os.unlink(os.path.join(trial_dir, "trial.json"))
        os.unlink(os.path.join(trial_dir, "enrollment.json"))
        # Sin copias SP y con base de datos existente: fail-closed.
        with self.assertRaises(TrialBlocked):
            abcell_core.init(self.data_dir, COMPONENTS)


if __name__ == "__main__":
    unittest.main()
