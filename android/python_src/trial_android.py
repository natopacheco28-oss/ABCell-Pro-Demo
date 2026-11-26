"""Prueba de siete días para la demo de Android (versión port de trial.py).

Igual que en la versión de escritorio: la prueba se inicia la primera vez que se
abre la app en el dispositivo y dura 7 días naturales (168 horas). Al vencer, la
app no se puede volver a ejecutar.

Adaptaciones a Android:
- La huella de hardware (HWID) la suministra Kotlin (ANDROID_ID, Build.*), no
  hay registro de Windows ni PowerShell.
- Los registros viven en el directorio privado de la app, con una copia
  adicional (inscripción del dispositivo) para que borrar un registro no
  reinicia la prueba. Kotlin puede aportar copias extra desde SharedPreferences.
- Se conservan las mismas protecciones: marca de nivel máximo, ancla
  monotónica, tolerancia al retroceso del reloj y verificación de integridad
  (HMAC) del registro.

Es una disuasión robusta, no un DRM inviolable: borrar los datos de la app
(o hacer factoría) borra también el registro y reinicia una prueba.
"""
from __future__ import annotations

import hashlib
import hmac
import json
import math
import os
from pathlib import Path
import tempfile
import time
from dataclasses import dataclass

DURATION = 7 * 24 * 60 * 60
CLOCK_TOLERANCE = 300
# Mismo secreto de integridad que la versión de escritorio. No es un secreto
# de seguridad: solo detecta ediciones casuales del registro local.
_INTEGRITY_KEY = b"ABCell-Pro-Full-Trial-record-v2"


class TrialBlocked(RuntimeError):
    pass


# ---------------------------------------------------------------------------
# Huella de hardware (HWID)
# ---------------------------------------------------------------------------
def hardware_id(components: list) -> str:
    """Hash estable de los identificadores del dispositivo suministrados por Kotlin."""
    limpas = [str(c).strip() for c in (components or []) if c and str(c).strip()]
    if not limpas:
        limpas = ["abc-pro-demo-fallback"]
    payload = "|".join(limpas)
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()[:32]


# ---------------------------------------------------------------------------
# Almacenes de registro (archivos del directorio privado de la app)
# ---------------------------------------------------------------------------
class FileRecord:
    def __init__(self, path):
        self.path = Path(path)

    def read(self):
        try:
            return self.path.read_text(encoding="utf-8")
        except FileNotFoundError:
            return None

    def write(self, raw):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        temp = None
        try:
            with tempfile.NamedTemporaryFile(
                "w", encoding="utf-8", dir=str(self.path.parent),
                delete=False, suffix=".tmp",
            ) as output:
                temp = output.name
                output.write(raw)
            os.replace(temp, self.path)
        finally:
            if temp and os.path.exists(temp):
                os.unlink(temp)


def decode_enrollment_record(raw: str) -> dict:
    """Decodifica la inscripción del dispositivo (sin último acceso)."""
    try:
        wrapper = json.loads(raw)
        record = wrapper["record"]
        body = json.dumps(record, sort_keys=True, separators=(",", ":"))
        checksum = hmac.new(_INTEGRITY_KEY, body.encode(), hashlib.sha256).hexdigest()
        if not hmac.compare_digest(checksum, wrapper["integrity"]):
            raise ValueError("Integridad incorrecta")
        if record["version"] != 2:
            raise ValueError("Versión incorrecta")
        if not record.get("hwid"):
            raise ValueError("Falta la huella de hardware")
        if type(record["started_at"]) is not int or record["started_at"] <= 0:
            raise ValueError("Fecha incorrecta")
        return record
    except (ValueError, TypeError, KeyError, AttributeError) as exc:
        raise TrialBlocked(
            "El registro de la prueba es inválido. Contacta al proveedor; "
            "tus datos no se han borrado."
        ) from exc


@dataclass(frozen=True)
class TrialStatus:
    started_at: int
    expires_at: int
    remaining_seconds: int

    @property
    def days_left(self):
        return max(0, math.ceil(self.remaining_seconds / 86400))


def encode_record(data: dict) -> str:
    body = json.dumps(data, sort_keys=True, separators=(",", ":"))
    checksum = hmac.new(_INTEGRITY_KEY, body.encode(), hashlib.sha256).hexdigest()
    return json.dumps({"record": data, "integrity": checksum})


def decode_record(raw: str) -> dict:
    try:
        wrapper = json.loads(raw)
        record = wrapper["record"]
        body = json.dumps(record, sort_keys=True, separators=(",", ":"))
        checksum = hmac.new(_INTEGRITY_KEY, body.encode(), hashlib.sha256).hexdigest()
        if not hmac.compare_digest(checksum, wrapper["integrity"]):
            raise ValueError("Integridad incorrecta")
        if record["version"] != 2:
            raise ValueError("Versión incorrecta")
        for key in ("started_at", "last_seen"):
            if type(record[key]) is not int or record[key] <= 0:
                raise ValueError("Fecha incorrecta")
        if record["last_seen"] < record["started_at"]:
            raise ValueError("Fechas incoherentes")
        if not record.get("hwid"):
            raise ValueError("Falta la huella de hardware")
        return record
    except (ValueError, TypeError, KeyError, AttributeError) as exc:
        raise TrialBlocked(
            "El registro de la prueba es inválido. Contacta al proveedor; "
            "tus datos no se han borrado."
        ) from exc


class Trial:
    """Registro y control de la prueba de 7 días en Android."""

    def __init__(self, directory, *, clock=time.time, monotonic=time.monotonic,
                 records=None, hwid_fn=None, data_check=None,
                 enrollment_records=None):
        self.directory = Path(directory)
        self.clock = clock
        self.monotonic = monotonic
        self.hwid_fn = hwid_fn or (lambda: "")
        self.data_check = str(data_check) if data_check else None
        # Registro principal de la prueba.
        self.records = records if records is not None else [
            FileRecord(self.directory / "trial.json")
        ]
        # Inscripción del dispositivo: copia extra que no se borra al borrar
        # el registro principal.
        self.enrollment_records = (
            enrollment_records if enrollment_records is not None else
            [FileRecord(self.directory / "enrollment.json")]
        )
        self._anchor_wall = None
        self._anchor_tick = None

    def require_active(self) -> TrialStatus:
        try:
            return self._check()
        except (OSError, UnicodeError) as exc:
            raise TrialBlocked(
                "No se pudo leer o guardar el registro de la prueba. "
                "Revisa los permisos de la app; no se borraron datos."
            ) from exc

    def _load(self, storages, decoder=decode_record):
        loaded = []
        for storage in storages:
            raw = storage.read()
            if raw is not None:
                loaded.append(decoder(raw))
        return loaded

    def _check(self):
        now = int(self.clock())
        if now <= 0:
            raise TrialBlocked("La fecha del dispositivo no es válida.")
        hwid = self.hwid_fn()
        trial_records = self._load(self.records, decode_record)
        enrollment_records = self._load(
            self.enrollment_records, decode_enrollment_record
        )

        if trial_records:
            # La prueba ya está en curso. Verificar que es el mismo dispositivo.
            for record in trial_records:
                if record["hwid"] != hwid:
                    raise TrialBlocked(
                        "Esta demo está registrada para otro dispositivo. La "
                        "prueba de 7 días no se puede trasladar a otro equipo."
                    )
            started = min(record["started_at"] for record in trial_records)
            high_water = max(record["last_seen"] for record in trial_records)
        else:
            # Sin registro principal: revisar la inscripción del dispositivo.
            if enrollment_records:
                enrolled_hwid = enrollment_records[0]["hwid"]
                enrolled_at = min(
                    record["started_at"] for record in enrollment_records
                )
                if enrolled_hwid != hwid:
                    raise TrialBlocked(
                        "Este dispositivo ya tuvo una prueba registrada para "
                        "otro equipo. Contacta al proveedor."
                    )
                raise TrialBlocked(
                    "La prueba de 7 días ya se inició en este dispositivo. "
                    "Borrar registros o reinstalarla no reinicia el plazo."
                )
            # Primera apertura en este dispositivo: perder el registro no debe
            # reiniciar una prueba si la base de datos ya existe.
            if self.data_check and os.path.exists(self.data_check):
                raise TrialBlocked(
                    "Falta el registro de una prueba ya iniciada. "
                    "Tus datos siguen guardados."
                )
            started = high_water = now

        if self._anchor_wall is not None:
            high_water = max(
                high_water, int(self._anchor_wall + self.monotonic() - self._anchor_tick)
            )
        if now + CLOCK_TOLERANCE < high_water:
            raise TrialBlocked(
                "Se detectó un atraso del reloj. Corrige la fecha y hora del "
                "dispositivo para continuar la prueba."
            )
        effective = max(now, high_water)

        # Escribir el registro principal y la inscripción en todos los almacenes.
        raw_trial = encode_record({"version": 2, "started_at": started,
                                   "last_seen": effective, "hwid": hwid})
        for storage in self.records:
            storage.write(raw_trial)
        raw_enroll = encode_record({"version": 2, "started_at": started,
                                    "enrolled_at": started, "hwid": hwid})
        for storage in self.enrollment_records:
            storage.write(raw_enroll)

        if effective >= started + DURATION:
            raise TrialBlocked(
                "Los 7 días de prueba han terminado. Solicita ABCell Pro "
                "completo. Tus datos no se han borrado."
            )
        if self._anchor_wall is None:
            self._anchor_wall = effective
            self._anchor_tick = self.monotonic()
        return TrialStatus(started, started + DURATION, started + DURATION - effective)
