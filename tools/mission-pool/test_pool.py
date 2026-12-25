import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import pool


class AuthoringTest(unittest.TestCase):
    def test_draft_and_reason_rules(self):
        rows = pool.slots()
        pool.check(rows)
        self.assertEqual(150, len(rows))
        self.assertEqual(40, len({r["frame"] for r in rows.values()}))
        self.assertTrue(all(r["fixed"].strip() and r["variable"].strip() for r in rows.values()))
        reasons = pool.reason_slots()
        self.assertEqual(12, len(reasons))
        for row in reasons.values():
            self.assertEqual([], pool.reason_issues(row, row))
        water = next(row for row in rows.values() if row["element"] == "WATER" and row["means"] == "COLOR")
        self.assertEqual([], pool.issues(water, water))
        self.assertIn("색 낱말", pool.issues(water, dict(water, title="은색 컵 놓기")))

    def test_hint_source_and_connective_comma(self):
        row = pool.slots()["wood-color-spell-01"]
        candidate = dict(title="초록색 펜 두기", description="책상 가운데, 손이 닿는 자리에 초록색 펜을 놓아요.", hint="책상 가운데, 초록색 펜")
        self.assertEqual([], pool.issues(row, candidate))
        self.assertIn("본문에 없는 힌트: 연필", pool.issues(row, dict(candidate, hint="책상, 연필")))
        self.assertIn("말씨 또는 금칙어", pool.issues(row, dict(candidate, description="책상에 물건을 놓고, 그 옆에 작은 펜을 놓아요.")))
        self.assertIn("본문에 없는 힌트: 색", pool.issues(row, dict(candidate, hint="색")))

    def test_hint_particles_and_length_limits(self):
        row = pool.slots()["wood-color-spell-01"]
        candidate = dict(title="초록색 펜 두기", description="책상이나 선반에 초록색 펜을 하나 놓아요.", hint="책상")
        self.assertEqual([], pool.issues(row, candidate))
        invalid = dict(candidate, description="책상" + "이나" * 17 + "X.")
        self.assertIn("본문에 없는 힌트: 책상", pool.issues(row, invalid))
        too_long = dict(candidate, description="책상" + "이나" * 100 + "X.")
        self.assertEqual(["실천 안내 길이 또는 마침표"], pool.issues(row, too_long))

    def test_rejects_emoji_in_all_candidate_fields(self):
        row = pool.slots()["wood-color-spell-01"]
        for field in pool.FIELDS:
            for symbol in ("\u2764", "\U0001F7E2", "1\ufe0f\u20e3"):
                self.assertIn("이모지", pool.issues(row, dict(row, **{field: row[field] + symbol})))

    def test_retry_only_failed_slots_and_resume_after_interruption(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            prompts, work = root / "prompts", root / "work"
            prompts.mkdir()
            rows = dict(list(pool.slots().items())[:2])
            first, second = rows
            pool.dump(prompts / "batch.json", {"slots": rows})
            valid = {k: [row, {}, {"title": "탈락"}] for k, row in rows.items()}
            invalid = [{}, {"title": "탈락"}, {"hint": "누락"}]

            def reply(options):
                return subprocess.CompletedProcess([], 0, json.dumps(options), "")

            args = (rows, prompts, work, "fixture", ["fixture"])
            with patch("pool.subprocess.run", side_effect=[
                reply({first: valid[first], second: invalid}), InterruptedError,
            ]):
                with self.assertRaises(InterruptedError):
                    pool.generate(*args)
            with patch("pool.subprocess.run", return_value=reply({second: valid[second]})) as run:
                pool.generate(*args)
                run.assert_called_once()
                request = json.loads(run.call_args.kwargs["input"])
                self.assertEqual({second: rows[second]}, request["slots"])
                self.assertEqual(invalid, request["retryFeedback"][0]["candidates"])
                self.assertTrue(all(request["retryFeedback"][0]["errors"]))
            self.assertEqual(valid, json.loads((work / "responses/batch.json").read_text(encoding="utf-8")))

    def test_missing_slot_retries_twice_without_replacing_accepted_group(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            prompts, work = root / "prompts", root / "work"
            prompts.mkdir()
            rows = dict(list(pool.slots().items())[:2])
            first, second = rows
            pool.dump(prompts / "batch.json", {"slots": rows})
            partial = json.dumps({first: [rows[first], {}, {"title": "탈락"}]})
            with patch("pool.subprocess.run", side_effect=[
                subprocess.CompletedProcess([], 0, output, "") for output in (partial, "bad json", "{}")
            ]) as run:
                with self.assertRaisesRegex(ValueError, "재작성 한도"):
                    pool.generate(rows, prompts, work, "fixture", ["fixture"])
                requests = [list(json.loads(c.kwargs["input"])["slots"]) for c in run.call_args_list]
                self.assertEqual([[first, second], [second], [second]], requests)
                self.assertFalse((work / "responses/batch.json").exists())

    def test_generate_resume_select_and_export(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            prompts, work = root / "prompts", root / "work"
            rows = pool.slots()
            pool.prompts(rows, prompts, 10)
            self.assertEqual(15, len(list(prompts.iterdir())))
            model = root / "fixture.py"
            model.write_text("""
import json, sys
slots = json.load(sys.stdin)["slots"]
print(json.dumps({k: [dict(title=v["title"], description=v["description"], hint=h)
                      for h in (v["hint"], "그림", "물건")] for k, v in slots.items()}))
""", encoding="utf-8")
            cmd = [sys.executable, str(model)]
            pool.generate(rows, prompts, work, "fixture", cmd)
            model.unlink()
            pool.generate(rows, prompts, work, "fixture", cmd)
            responses = work / "responses"
            report = pool.review(rows, responses)
            self.assertEqual(450, sum(map(len, report.values())))
            choices, output = root / "choices.json", root / "seed.sql"
            pool.dump(choices, {k: {"index": 0, "reason": "테스트", "sha256": report[k][0]["sha256"]} for k in report})
            with patch.object(sys, "argv", ["pool.py", "build", str(responses), str(choices), str(output)]):
                pool.main()
            self.assertEqual(pool.sql(rows).splitlines()[1:], output.read_text(encoding="utf-8").splitlines()[1:])

            batch = responses / "EARTH-COLOR-1.json"
            data = json.loads(batch.read_text(encoding="utf-8"))
            code = next(iter(data))
            changed = dict(data[code][0], title="노란색 손으로 쓰기")
            self.assertEqual([], pool.issues(rows[code], changed))
            data[code][0] = changed
            pool.dump(batch, data)
            output.unlink()
            with patch.object(sys, "argv", ["pool.py", "build", str(responses), str(choices), str(output)]):
                with self.assertRaisesRegex(ValueError, "후보 변경"):
                    pool.main()
            self.assertFalse(output.exists())


if __name__ == "__main__":
    unittest.main()
