import json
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

    def test_rejects_emoji_in_all_candidate_fields(self):
        row = pool.slots()["wood-color-spell-01"]
        for field in pool.FIELDS:
            for symbol in ("\u2764", "\U0001F7E2", "1\ufe0f\u20e3"):
                self.assertIn("이모지", pool.issues(row, dict(row, **{field: row[field] + symbol})))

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
""")
            cmd = [sys.executable, str(model)]
            pool.generate(rows, prompts, work, "fixture", cmd)
            model.unlink()
            pool.generate(rows, prompts, work, "fixture", cmd)
            responses = work / "responses"
            report = pool.review(rows, responses)
            self.assertEqual(450, sum(map(len, report.values())))
            choices, output = root / "choices.json", root / "seed.sql"
            pool.dump(choices, {k: {"index": 0, "reason": "테스트"} for k in report})
            with patch.object(sys, "argv", ["pool.py", "build", str(responses), str(choices), str(output)]):
                pool.main()
            self.assertEqual(pool.sql(rows).splitlines()[1:], output.read_text().splitlines()[1:])


if __name__ == "__main__":
    unittest.main()
