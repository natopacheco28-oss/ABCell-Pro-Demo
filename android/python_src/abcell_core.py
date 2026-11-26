"""Facade Python para la app Android (Chaquopy).

Expone la lógica de negocio existente del proyecto (database, core, services,
config, integrations/whatsapp_center) como una API de funciones JSON: Kotlin
manda y recibe strings JSON, el núcleo sigue siendo el mismo código de
escritorio. Sin dependencias de terceros: solo stdlib.

Estado (DatabaseManager, ConfigManager, Trial) vive en variables de módulo del
proceso de Python de Chaquopy, inicializado una vez con `init`.
"""
from __future__ import annotations

import json
import threading
from datetime import datetime

from config.settings import ConfigManager, DEFAULT_CONFIG
from database.db_manager import DatabaseManager
from services.workshop_service import WorkshopService
from integrations.whatsapp_center import WhatsAppCenter

from trial_android import Trial, TrialBlocked, TrialStatus

_lock = threading.RLock()

_db: DatabaseManager | None = None
_config: ConfigManager | None = None
_service: WorkshopService | None = None
_wa: WhatsAppCenter | None = None
_trial: Trial | None = None
_hwid: str = ""


def _json(value) -> str:
    return json.dumps(value, ensure_ascii=False)


def _parse_json(raw: str):
    return json.loads(raw)


# ---------------------------------------------------------------------------
# Inicialización y prueba de 7 días
# ---------------------------------------------------------------------------
def init(data_dir: str, hwid_components: list, sp_trial_json: str = "",
         sp_enroll_json: str = "") -> str:
    """Prepara datos, configuración y prueba. Lanza TrialBlocked si bloqueada.

    data_dir: directorio privado de la app donde viven la base de datos,
    config.json y la carpeta trial/. hwid_components: identificadores del
    dispositivo suministrados por Kotlin. sp_*_json: copias de respaldo del
    registro de la prueba (SharedPreferences), que no reinician la prueba si
    se borra el archivo local.
    """
    global _db, _config, _service, _wa, _trial, _hwid
    with _lock:
        import os
        os.makedirs(data_dir, exist_ok=True)
        db_path = os.path.join(data_dir, "abcell_taller.db")
        # La base debe existir de una sesión PREVIA para que el trial falle
        # cerrado: se verifica antes de crearla (como en escritorio, donde la
        # verificación de la prueba ocurre antes de abrir la base).
        db_existe = os.path.exists(db_path)
        _db = DatabaseManager(db_path)
        _config = ConfigManager(os.path.join(data_dir, "config.json"))
        _service = WorkshopService(_db, _config)
        _wa = WhatsAppCenter(_db, _config)

        from trial_android import hardware_id
        _hwid = hardware_id(hwid_components)

        trial_dir = os.path.join(data_dir, "trial")
        trial_records = [_FileRecordLocal(os.path.join(trial_dir, "trial.json"))]
        enrollment_records = [
            _FileRecordLocal(os.path.join(trial_dir, "enrollment.json"))
        ]
        if sp_trial_json:
            trial_records.append(_RawRecord(sp_trial_json))
        if sp_enroll_json:
            enrollment_records.append(_RawRecord(sp_enroll_json))

        _trial = Trial(
            trial_dir,
            records=trial_records,
            enrollment_records=enrollment_records,
            hwid_fn=lambda: _hwid,
            data_check=db_path if db_existe else None,
        )
        status = _trial.require_active()
        return _json(_trial_status(status))


class _FileRecordLocal:
    """Compatible con el FileRecord de trial_android."""

    def __init__(self, path: str):
        self.path = path

    def read(self):
        import os
        try:
            with open(self.path, encoding="utf-8") as handle:
                return handle.read()
        except FileNotFoundError:
            return None

    def write(self, raw):
        import os
        import tempfile
        folder = os.path.dirname(self.path)
        os.makedirs(folder, exist_ok=True)
        temp = None
        try:
            with tempfile.NamedTemporaryFile(
                "w", encoding="utf-8", dir=folder, delete=False, suffix=".tmp",
            ) as output:
                temp = output.name
                output.write(raw)
            os.replace(temp, self.path)
        finally:
            if temp and os.path.exists(temp):
                os.unlink(temp)


class _RawRecord:
    """Copia de respaldo en memoria (viene de SharedPreferences)."""

    def __init__(self, raw: str):
        self.raw = raw

    def read(self):
        return self.raw

    def write(self, raw):
        self.raw = raw


def _trial_status(status: TrialStatus) -> dict:
    return {
        "started_at": status.started_at,
        "expires_at": status.expires_at,
        "remaining_seconds": status.remaining_seconds,
        "days_left": status.days_left,
    }


def trial_status() -> str:
    """Estado actual de la prueba (sin lanzar bloqueo)."""
    with _lock:
        _check_ready()
        return _json(_trial_status(_trial.require_active()))


def _check_ready():
    if _db is None or _config is None or _service is None or _trial is None:
        raise RuntimeError("La app no está inicializada.")


def _require_blocked_message(exc: Exception) -> str:
    if isinstance(exc, TrialBlocked):
        return str(exc)
    return "Error en la prueba. Contacta al proveedor."


# ---------------------------------------------------------------------------
# Órdenes, pagos, dashboard, clientes
# ---------------------------------------------------------------------------
def orders_list(busqueda: str = "", estatus: str = "Todos",
                categoria: str = "Todas") -> str:
    with _lock:
        _check_ready()
        return _json(_service.listar_ordenes(busqueda, estatus, categoria))


def order_get(folio: int) -> str:
    with _lock:
        _check_ready()
        return _json(_service.obtener_orden(folio))


def order_create(datos_json: str) -> str:
    with _lock:
        _check_ready()
        folio = _service.crear_orden(_parse_json(datos_json))
        return _json({"folio": folio})


def order_update_detalle(folio: int, estatus: str, ubicacion: str,
                         notas: str, liquidar: bool, metodo: str) -> str:
    with _lock:
        _check_ready()
        orden = _service.actualizar_orden_detalle(
            int(folio), estatus, ubicacion, notas, bool(liquidar), metodo
        )
        return _json(orden)


def order_update_datos(folio: int, datos_json: str) -> str:
    with _lock:
        _check_ready()
        ok = _service.actualizar_orden_datos(int(folio), _parse_json(datos_json))
        return _json({"ok": bool(ok)})


def order_delete(folio: int) -> str:
    with _lock:
        _check_ready()
        return _json({"ok": bool(_service.eliminar_orden(int(folio)))})


def pago_registrar(folio: int, monto: float, metodo: str = "Efectivo") -> str:
    with _lock:
        _check_ready()
        return _json(_service.registrar_pago(int(folio), float(monto), metodo))


def dashboard(categoria: str = "Todas") -> str:
    with _lock:
        _check_ready()
        return _json(_service.obtener_metricas_dashboard(categoria))


def clientes(busqueda: str = "") -> str:
    with _lock:
        _check_ready()
        return _json(_service.listar_clientes(busqueda))


# ---------------------------------------------------------------------------
# Catálogo, ubicaciones, inventario
# ---------------------------------------------------------------------------
def catalogo_listar(solo_activos: bool = False) -> str:
    with _lock:
        _check_ready()
        return _json(_service.listar_servicios(bool(solo_activos)))


def catalogo_guardar(datos_json: str) -> str:
    with _lock:
        _check_ready()
        return _json({"id": _service.guardar_servicio(_parse_json(datos_json))})


def catalogo_actualizar(servicio_id: int, datos_json: str) -> str:
    with _lock:
        _check_ready()
        return _json({"ok": bool(_service.actualizar_servicio(
            int(servicio_id), _parse_json(datos_json)))})


def catalogo_eliminar(servicio_id: int) -> str:
    with _lock:
        _check_ready()
        return _json({"ok": bool(_service.eliminar_servicio(int(servicio_id)))})


def ubicaciones_listar(solo_activas: bool = True) -> str:
    with _lock:
        _check_ready()
        return _json(_service.listar_ubicaciones(bool(solo_activas)))


def ubicacion_guardar(nombre: str, tipo: str = "General", descripcion: str = "") -> str:
    with _lock:
        _check_ready()
        guardado = _service.guardar_ubicacion(nombre, tipo, descripcion)
        return _json({"ok": bool(guardado), "nombre": guardado})


def ubicacion_actualizar(ubicacion_id: int, nombre: str, tipo: str = "General",
                         descripcion: str = "") -> str:
    with _lock:
        _check_ready()
        return _json({"ok": bool(_service.actualizar_ubicacion(
            int(ubicacion_id), nombre, tipo, descripcion))})


def ubicacion_eliminar(ubicacion_id: int) -> str:
    with _lock:
        _check_ready()
        return _json({"ok": bool(_service.eliminar_ubicacion(int(ubicacion_id)))})


def inventario_listar(busqueda: str = "", categoria: str = "Todas",
                      filtro_stock: str = "Todos") -> str:
    with _lock:
        _check_ready()
        return _json(_service.listar_inventario(busqueda, categoria, filtro_stock))


def inventario_obtener(producto_id: int) -> str:
    with _lock:
        _check_ready()
        return _json(_service.obtener_producto_inventario(int(producto_id)))


def inventario_guardar(datos_json: str) -> str:
    with _lock:
        _check_ready()
        return _json({"id": _service.guardar_producto_inventario(_parse_json(datos_json))})


def inventario_actualizar(producto_id: int, datos_json: str) -> str:
    with _lock:
        _check_ready()
        return _json({"ok": bool(_service.actualizar_producto_inventario(
            int(producto_id), _parse_json(datos_json)))})


def inventario_ajustar(producto_id: int, delta: int) -> str:
    with _lock:
        _check_ready()
        return _json(_service.ajustar_stock_inventario(int(producto_id), int(delta)))


def inventario_eliminar(producto_id: int) -> str:
    with _lock:
        _check_ready()
        return _json({"ok": bool(_service.eliminar_producto_inventario(int(producto_id)))})


def inventario_resumen() -> str:
    with _lock:
        _check_ready()
        return _json(_service.obtener_resumen_inventario())


# ---------------------------------------------------------------------------
# Configuración
# ---------------------------------------------------------------------------
def config_get() -> str:
    with _lock:
        _check_ready()
        return _json(dict(_config.data))


def config_save_taller(nombre: str, telefono: str, direccion: str,
                       logo_rel: str, garantia: str) -> str:
    """Guarda los datos del taller. El logo se recibe ya en PNG (Kotlin lo
    guarda en data/logos) para no depender de Pillow en Android."""
    with _lock:
        _check_ready()
        nombre = (nombre or "").strip()
        if not nombre:
            raise ValueError("Escribe el nombre del taller.")
        logo = (logo_rel or "").strip()
        _config.set("identidad", "nombre_establecimiento", nombre)
        _config.set("identidad", "linea_1_ticket", nombre.split(maxsplit=1)[0])
        _config.set("identidad", "linea_2_ticket",
                    nombre.split(maxsplit=1)[1] if " " in nombre else "")
        _config.set("identidad", "logo_personalizado", logo)
        _config.set("notas", "nombre_comercial", nombre)
        _config.set("notas", "mostrar_logo", bool(logo))
        for clave, valor in (("telefono", telefono), ("direccion", direccion)):
            _config.set("contacto", clave, (valor or "").strip())
            _config.set("notas", clave, (valor or "").strip())
        _config.set("notas", "politicas_garantia", (garantia or "").strip())
        _config.save()
        return _json(dict(_config.data))


def config_set(seccion: str, clave: str, valor_json: str) -> str:
    with _lock:
        _check_ready()
        _config.set(seccion, clave, _parse_json(valor_json))
        _config.save()
        return _json({"ok": True})


def config_default() -> str:
    return _json(DEFAULT_CONFIG)


# ---------------------------------------------------------------------------
# Reportes y WhatsApp
# ---------------------------------------------------------------------------
def reporte_financiero() -> str:
    with _lock:
        _check_ready()
        return _json(_service.generar_reporte_financiero())


def wa_mensaje(tipo: str, folio: int) -> str:
    """Construye el mensaje de WhatsApp para una orden, registra el historial
    y devuelve teléfono, mensaje y URL wa.me."""
    with _lock:
        _check_ready()
        orden = _service.obtener_orden(int(folio))
        if not orden:
            raise ValueError("No existe la orden.")
        mensaje = _wa.construir_mensaje(tipo, orden)
        telefono = str(orden.get("cliente_tel") or "")
        _wa.registrar_notificacion(
            int(folio), orden.get("cliente_nombre", ""), telefono,
            tipo, mensaje,
        )
        return _json({
            "telefono": telefono,
            "mensaje": mensaje,
            "url": _wa.generar_url_wa(telefono, mensaje),
        })


def wa_notificaciones(busqueda: str = "") -> str:
    with _lock:
        _check_ready()
        return _json(_wa.listar_notificaciones(busqueda))


def equipo_categorias() -> str:
    from core.catalog_data import CATEGORIAS_EQUIPO
    return _json(list(CATEGORIAS_EQUIPO))


def pagos_historial(folio: int) -> str:
    with _lock:
        _check_ready()
        return _json(_db.consultar_todos(
            "SELECT * FROM pagos_orden WHERE folio = ? ORDER BY id ASC",
            (int(folio),),
        ))


def now_text() -> str:
    return datetime.now().strftime("%Y-%m-%d %H:%M:%S")
