"""Prueba de 7 días con HWID: reloj y almacenamiento aislados, nunca del perfil real."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from trial import Trial, TrialBlocked, FileRecord, DURATION, decode_record, encode_record


class MemoryRecord:
    def __init__(self):
        self.raw = None

    def read(self):
        return self.raw

    def write(self, raw):
        self.raw = raw


class FullTrialTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.now = 1800000000
        self.tick = 1000
        self.hwid = "hwid-pc-ejemplo"
        self.record = FileRecord(self.root / "trial.json")
        self.enroll = FileRecord(self.root / "enrollment.json")
        self.mirror = MemoryRecord()
        self.enroll_mirror = MemoryRecord()
        self.trial = self.new_trial()

    def new_trial(self, hwid=None, data_check=None, enrollment_extra=None):
        return Trial(
            self.root, clock=lambda: self.now, monotonic=lambda: self.tick,
            records=[self.record, self.mirror], hwid_fn=lambda: (hwid or self.hwid),
            data_check=data_check,
            enrollment_records=[self.enroll, self.enroll_mirror,
                                *[FileRecord(p) for p in (enrollment_extra or [])]],
        )

    def advance(self, seconds):
        self.now += seconds
        self.tick += seconds

    def test_start_only_on_first_check_and_preserve_on_reopen(self):
        self.assertFalse((self.root / "trial.json").exists())
        first = self.trial.require_active()
        self.assertEqual(first.remaining_seconds, DURATION)
        self.assertEqual(first.days_left, 7)
        # La inscripción de la PC se escribe al primer inicio.
        self.assertTrue((self.root / "enrollment.json").exists())
        self.advance(3 * 86400)
        other = self.new_trial().require_active()
        self.assertEqual(other.started_at, first.started_at)
        self.assertEqual(other.days_left, 4)

    def test_expires_exactly_after_168_hours_while_closed(self):
        self.trial.require_active()
        self.advance(DURATION - 1)
        self.assertEqual(self.new_trial().require_active().remaining_seconds, 1)
        self.advance(1)
        with self.assertRaisesRegex(TrialBlocked, "terminado"):
            self.new_trial().require_active()
        self.now -= 86400
        with self.assertRaises(TrialBlocked):
            self.new_trial().require_active()

    def test_rollback_and_frozen_clock_are_blocked(self):
        self.trial.require_active()
        self.now -= 3600
        with self.assertRaisesRegex(TrialBlocked, "atraso"):
            self.trial.require_active()
        self.now += 3600
        self.tick += 600
        with self.assertRaisesRegex(TrialBlocked, "atraso"):
            self.trial.require_active()

    def test_small_clock_adjustment_does_not_extend_deadline(self):
        first = self.trial.require_active()
        self.advance(600)
        self.trial.require_active()
        self.now -= 120
        status = self.trial.require_active()
        self.assertEqual(status.expires_at, first.expires_at)
        self.assertEqual(status.remaining_seconds, DURATION - 600)

    def test_hwid_mismatch_on_existing_trial_blocks(self):
        self.trial.require_active()
        # Intentar usar la misma prueba en otra PC.
        with self.assertRaisesRegex(TrialBlocked, "otra PC"):
            self.new_trial(hwid="hwid-otra-pc").require_active()

    def test_deleting_trial_record_does_not_restart_because_enrollment_exists(self):
        first = self.trial.require_active()
        self.advance(86400)
        self.record.path.unlink()
        self.mirror.raw = None
        with self.assertRaisesRegex(TrialBlocked, "ya se inició"):
            self.new_trial().require_active()
        # La inscripción sigue intacta.
        self.assertEqual(json.loads(self.enroll.path.read_text())["record"]["hwid"], self.hwid)
        self.assertEqual(json.loads(self.enroll.path.read_text())["record"]["started_at"], first.started_at)

    def test_enrollment_from_other_pc_blocks_on_this_pc(self):
        # Inscripción hecha en PC A; esta PC tiene otra HWID.
        self.enroll.write(encode_record(
            {"version": 2, "started_at": self.now - 86400, "enrolled_at": self.now - 86400,
             "hwid": "hwid-pc-A"}
        ))
        with self.assertRaisesRegex(TrialBlocked, "otro equipo"):
            self.new_trial().require_active()

    def test_enrollment_extra_copy_written(self):
        extra = self.root / "data" / ".abc_enroll.json"
        self.new_trial(enrollment_extra=[extra]).require_active()
        self.assertTrue(extra.exists())
        record = json.loads(extra.read_text())["record"]
        self.assertEqual(record["hwid"], self.hwid)

    def test_corrupt_or_edited_state_fails_closed(self):
        self.trial.require_active()
        raw = json.loads(self.record.path.read_text())
        raw["record"]["started_at"] += 86400
        self.record.path.write_text(json.dumps(raw))
        with self.assertRaisesRegex(TrialBlocked, "inválido"):
            self.new_trial().require_active()

    def test_no_state_with_existing_data_does_not_start_new_trial(self):
        data_db = self.root / "abcell_taller.db"
        data_db.touch()
        with self.assertRaisesRegex(TrialBlocked, "Falta el registro"):
            self.new_trial(data_check=data_db).require_active()

    def test_storage_failure_fails_closed(self):
        with patch.object(self.record, "write", side_effect=PermissionError("no")):
            with self.assertRaisesRegex(TrialBlocked, "permisos"):
                self.trial.require_active()

    def test_invalid_schema_is_not_silently_restarted(self):
        for raw in ('{}', 'null', '[]', '{"record":{},"integrity":"no"}'):
            with self.subTest(raw=raw), self.assertRaises(TrialBlocked):
                decode_record(raw)


if __name__ == "__main__":
    unittest.main()
