"""Prueba local de siete días con huella de hardware (HWID) para la demo completa.

La prueba se inicia la primera vez que se abre el programa en el perfil de
usuario de esa PC y dura 7 días naturales (168 horas). Al vencer, el programa
no se puede volver a ejecutar.

Proteccións (todo local, sin servidor):
- La prueba se vincula a la **huella de hardware** de la PC (HWID). Si se
  traslada a otro equipo, la HWID no coincide y se bloquea.
- El registro de la prueba se guarda en varios lugares (archivo del perfil,
  registro de Windows y copia en la carpeta de datos). Borrar un registro
  no reinicia la prueba si otra copia (la inscripción de la PC) sigue viva.
- Se detecta retroceso o congelamiento del reloj (marca de nivel máximo y
  ancla monotónica).

Es una disuasión robusta, no un DRM inviolable: borrar todos los registros,
cambiar de perfil de usuario, reinstalar el sistema o modificar el hardware
puede eludir un control local.
"""
from __future__ import annotations

import hashlib
import hmac
import json
import math
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import time
import uuid
from dataclasses import dataclass

DURATION = 7 * 24 * 60 * 60
CLOCK_TOLERANCE = 300
REGISTRY_KEY = r"Software\ABCell\ABCellPro7Dias"
# Solo detecta ediciones casuales; esta clave NO es un secreto de seguridad.
_INTEGRITY_KEY = b"ABCell-Pro-Full-Trial-record-v2"


# ---------------------------------------------------------------------------
# Huella de hardware (HWID)
# ---------------------------------------------------------------------------
def _windows_hwid_components() -> list[str]:
    """Identificadores estables de la PC en Windows."""
    components: list[str] = []
    # GUID de instalación de Windows (stable por instalación, no por componente).
    try:
        import winreg
        with winreg.OpenKey(
            winreg.HKEY_LOCAL_MACHINE, r"SOFTWARE\Microsoft\Cryptography"
        ) as key:
            guid, _ = winreg.QueryValueEx(key, "MachineGuid")
            if guid:
                components.append(str(guid))
    except Exception:
        pass
    # WMI: CPU, placa base y disco (stables por hardware).
    script = r"""
$ids = @()
$ids += (Get-CimInstance Win32_Processor -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty ProcessorId)
$ids += (Get-CimInstance Win32_BaseBoard -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty SerialNumber)
$ids += (Get-CimInstance Win32_DiskDrive -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty SerialNumber)
foreach ($i in $ids) { if ($i) { $i.Trim() } }
"""
    try:
        # CREATE_NO_WINDOW: evita que aparezca una ventana de consola (CMD)
        # al ejecutar PowerShell para leer los identificadores del hardware.
        kwargs = {}
        if sys.platform == "win32":
            kwargs["creationflags"] = 0x08000000  # CREATE_NO_WINDOW
        result = subprocess.run(
            ["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", script],
            capture_output=True, text=True, timeout=30, **kwargs,
        )
        for line in result.stdout.splitlines():
            line = line.strip()
            if line:
                components.append(line)
    except Exception:
        pass
    return components


def _linux_hwid_components() -> list[str]:
    """Identificadores estables en Linux (desarrollo/pruebas)."""
    components: list[str] = []
    for path in ("/etc/machine-id", "/var/lib/dbus/machine-id"):
        try:
            with open(path, encoding="utf-8") as handle:
                value = handle.read().strip()
            if value:
                components.append(value)
        except OSError:
            pass
    try:
        components.append(str(uuid.getnode()))
    except Exception:
        pass
    return components


def hardware_id() -> str:
    """Calcula la huella de hardware de la PC actual (hash estable)."""
    if sys.platform == "win32":
        components = _windows_hwid_components()
    else:
        components = _linux_hwid_components()
    components = [c.strip() for c in components if c and c.strip()]
    if not components:
        components = ["abc-pro-demo-fallback"]
    payload = "|".join(components)
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()[:32]


# ---------------------------------------------------------------------------
# Almacenes de registro
# ---------------------------------------------------------------------------
def profile_directory() -> Path:
    """Ubicación del registro de la prueba, fuera de la carpeta del programa.

    Así, volver a descomprimir el ZIP o mover el ejecutable no reinicia la
    prueba en el mismo perfil de usuario.
    """
    if sys.platform == "win32":
        base = Path(os.environ.get("LOCALAPPDATA") or Path.home() / "AppData" / "Local")
    else:
        base = Path(os.environ.get("XDG_DATA_HOME") or Path.home() / ".local" / "share")
    return base / "ABCellPro7Dias"


class TrialBlocked(RuntimeError):
    pass


def decode_enrollment_record(raw: str) -> dict:
    """Decodifica la inscripción de la PC (sin último acceso)."""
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


class FileRecord:
    def __init__(self, path: Path):
        self.path = path

    def read(self):
        try:
            return self.path.read_text(encoding="utf-8")
        except FileNotFoundError:
            return None

    def write(self, raw):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        temp = None
        try:
            with tempfile.NamedTemporaryFile("w", encoding="utf-8", dir=self.path.parent,
                                             delete=False, suffix=".tmp") as output:
                temp = output.name
                output.write(raw)
            os.replace(temp, self.path)
        finally:
            if temp and os.path.exists(temp):
                os.unlink(temp)


class WindowsRecord:
    """Respaldo transparente por usuario; no necesita permisos de administrador."""

    def __init__(self, value_name: str = "TrialState"):
        self.value_name = value_name

    def read(self):
        import winreg
        try:
            with winreg.OpenKey(winreg.HKEY_CURRENT_USER, REGISTRY_KEY) as key:
                raw, _ = winreg.QueryValueEx(key, self.value_name)
                return raw
        except FileNotFoundError:
            return None

    def write(self, raw):
        import winreg
        with winreg.CreateKey(winreg.HKEY_CURRENT_USER, REGISTRY_KEY) as key:
            winreg.SetValueEx(key, self.value_name, 0, winreg.REG_SZ, raw)


class Trial:
    def __init__(self, directory: Path | None = None, *, clock=time.time,
                 monotonic=time.monotonic, records=None, hwid_fn=None,
                 data_check: str | os.PathLike | None = None,
                 enrollment_records=None, enrollment_extra: list | None = None):
        self.directory = Path(directory) if directory is not None else profile_directory()
        self.clock = clock
        self.monotonic = monotonic
        self.hwid_fn = hwid_fn or hardware_id
        self.data_check = str(data_check) if data_check else None
        # Registro principal de la prueba.
        self.records = records if records is not None else [FileRecord(self.directory / "trial.json")]
        if records is None and sys.platform == "win32":
            self.records.append(WindowsRecord("TrialState"))
        # Inscripción de la PC: copia extra que no se borra al borrar el registro.
        if enrollment_records is not None:
            self.enrollment_records = list(enrollment_records)
        else:
            self.enrollment_records = [FileRecord(self.directory / "enrollment.json")]
            if sys.platform == "win32":
                self.enrollment_records.append(WindowsRecord("EnrollState"))
            for extra in (enrollment_extra or []):
                self.enrollment_records.append(FileRecord(Path(extra)))
        self._anchor_wall = None
        self._anchor_tick = None

    def require_active(self) -> TrialStatus:
        try:
            return self._check()
        except (OSError, UnicodeError) as exc:
            raise TrialBlocked(
                "No se pudo leer o guardar el registro de la prueba. "
                "Revisa los permisos de tu perfil; no se borraron datos."
            ) from exc

    def _load(self, storages, decoder=decode_record) -> list[dict]:
        loaded = []
        for storage in storages:
            raw = storage.read()
            if raw is not None:
                loaded.append(decoder(raw))
        return loaded

    def _check(self):
        now = int(self.clock())
        if now <= 0:
            raise TrialBlocked("La fecha de la PC no es válida.")
        hwid = self.hwid_fn()
        trial_records = self._load(self.records, decode_record)
        enrollment_records = self._load(self.enrollment_records, decode_enrollment_record)

        if trial_records:
            # La prueba ya está en curso. Verificar que es la misma PC.
            for record in trial_records:
                if record["hwid"] != hwid:
                    raise TrialBlocked(
                        "Esta demo está registrada para otra PC. La prueba de "
                        "7 días no se puede trasladar a otro equipo."
                    )
            started = min(record["started_at"] for record in trial_records)
            high_water = max(record["last_seen"] for record in trial_records)
        else:
            # Sin registro principal: revisar la inscripción de la PC.
            if enrollment_records:
                enrolled_hwid = enrollment_records[0]["hwid"]
                enrolled_at = min(record["started_at"] for record in enrollment_records)
                if enrolled_hwid != hwid:
                    raise TrialBlocked(
                        "Esta PC ya tuvo una prueba registrada para otro equipo. "
                        "Contacta al proveedor."
                    )
                raise TrialBlocked(
                    "La prueba de 7 días ya se inició en esta PC. Borrar "
                    "registros o descomprimir de nuevo no reinicia el plazo."
                )
            # Primera apertura en esta PC: perder el registro no debe reiniciar
            # una prueba si la base de datos ya existe.
            if self.data_check and os.path.exists(self.data_check):
                raise TrialBlocked(
                    "Falta el registro de una prueba ya iniciada. "
                    "Tus datos siguen guardados."
                )
            started = high_water = now

        if self._anchor_wall is not None:
            high_water = max(high_water, int(self._anchor_wall + self.monotonic() - self._anchor_tick))
        if now + CLOCK_TOLERANCE < high_water:
            raise TrialBlocked(
                "Se detectó un atraso del reloj. Corrige la fecha y hora de la PC "
                "para continuar la prueba."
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
                "Los 7 días de prueba han terminado. Solicita ABCell Pro completo. "
                "Tus datos no se han borrado."
            )
        if self._anchor_wall is None:
            self._anchor_wall = effective
            self._anchor_tick = self.monotonic()
        return TrialStatus(started, started + DURATION, started + DURATION - effective)
