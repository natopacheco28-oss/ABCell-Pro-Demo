"""Pruebas de la prueba de 7 días en Android (trial_android).

Usan directorios temporales y reloj controlado; nunca tocan la app real.
"""
import json
import os
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "android", "python_src"))

from trial_android import (  # noqa: E402
    Trial,
    TrialBlocked,
    encode_record,
    hardware_id,
)


class _FileRecord:
    def __init__(self, path):
        self.path = Path(path)

    def read(self):
        try:
            return self.path.read_text(encoding="utf-8")
        except FileNotFoundError:
            return None

    def write(self, raw):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self.path.write_text(raw, encoding="utf-8")


def _make_trial(tmpdir, clock_now, components=("dev-A",), hwid_fn=None):
    trial = Trial(
        os.path.join(tmpdir, "trial"),
        clock=lambda: clock_now[0],
        monotonic=lambda: 0.0,
        hwid_fn=hwid_fn or (lambda: hardware_id(list(components))),
        records=[_FileRecord(os.path.join(tmpdir, "trial", "trial.json"))],
        enrollment_records=[
            _FileRecord(os.path.join(tmpdir, "trial", "enrollment.json"))
        ],
    )
    return trial


class TrialAndroidTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.tmpdir = self._tmp.name
        self.now = [1_700_000_000]

    def tearDown(self):
        self._tmp.cleanup()

    def test_primera_apertura_inicia_prueba(self):
        trial = _make_trial(self.tmpdir, self.now)
        status = trial.require_active()
        self.assertEqual(status.days_left, 7)
        self.assertTrue((Path(self.tmpdir) / "trial" / "trial.json").exists())
        self.assertTrue((Path(self.tmpdir) / "trial" / "enrollment.json").exists())

    def test_borrar_registro_no_reinicia_prueba(self):
        trial = _make_trial(self.tmpdir, self.now)
        trial.require_active()
        (Path(self.tmpdir) / "trial" / "trial.json").unlink()
        # La inscripción sigue viva: no se puede reiniciar.
        trial2 = _make_trial(self.tmpdir, self.now)
        with self.assertRaises(TrialBlocked):
            trial2.require_active()

    def test_registro_tampered_bloquea(self):
        trial = _make_trial(self.tmpdir, self.now)
        trial.require_active()
        path = Path(self.tmpdir) / "trial" / "trial.json"
        raw = json.loads(path.read_text())
        raw["record"]["started_at"] -= 10 ** 9  # alterar sin re-firmar
        path.write_text(json.dumps(raw))
        trial2 = _make_trial(self.tmpdir, self.now)
        with self.assertRaises(TrialBlocked):
            trial2.require_active()

    def test_vencida_bloquea(self):
        trial = _make_trial(self.tmpdir, self.now)
        trial.require_active()
        self.now[0] = self.now[0] + 8 * 86400  # 8 días después
        trial2 = _make_trial(self.tmpdir, self.now)
        with self.assertRaises(TrialBlocked):
            trial2.require_active()

    def test_otro_dispositivo_bloquea(self):
        trial = _make_trial(self.tmpdir, self.now, components=("dev-A",))
        trial.require_active()
        trial2 = _make_trial(self.tmpdir, self.now, components=("dev-B",))
        with self.assertRaises(TrialBlocked):
            trial2.require_active()

    def test_retroceso_del_reloj_bloquea(self):
        trial = _make_trial(self.tmpdir, self.now)
        trial.require_active()
        self.now[0] = self.now[0] - 10 * 86400  # atrasar el reloj
        trial2 = _make_trial(self.tmpdir, self.now)
        with self.assertRaises(TrialBlocked):
            trial2.require_active()

    def test_tolerancia_de_minutos(self):
        trial = _make_trial(self.tmpdir, self.now)
        trial.require_active()
        self.now[0] = self.now[0] - 120  # 2 minutos de ajuste permitido
        trial2 = _make_trial(self.tmpdir, self.now)
        status = trial2.require_active()
        self.assertEqual(status.days_left, 7)

    def test_db_existe_sin_registro_bloquea(self):
        db_path = os.path.join(self.tmpdir, "abcell_taller.db")
        open(db_path, "w").close()
        trial = Trial(
            os.path.join(self.tmpdir, "trial"),
            clock=lambda: self.now[0],
            hwid_fn=lambda: hardware_id(["dev-A"]),
            data_check=db_path,
        )
        with self.assertRaises(TrialBlocked):
            trial.require_active()

    def test_hardware_id_estable(self):
        self.assertEqual(hardware_id(["a", "b"]), hardware_id(["a", "b"]))
        self.assertNotEqual(hardware_id(["a", "b"]), hardware_id(["a", "c"]))

    def test_encode_decode_roundtrip(self):
        raw = encode_record({"version": 2, "started_at": 1, "last_seen": 2,
                             "hwid": "x"})
        payload = json.loads(raw)
        self.assertIn("record", payload)
        self.assertIn("integrity", payload)


if __name__ == "__main__":
    unittest.main()
