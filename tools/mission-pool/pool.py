"""Offline mission authoring CLI. Run with --help for the authoring stages."""
import argparse
import csv
import hashlib
import json
import re
import subprocess
import sys
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent
RES = HERE.parents[1] / "core/business/src/main/resources/missions"
ELEMENTS = {
    "WOOD": ("초록색 초록 청록색 청록", "아침", "06:00–07:30"),
    "FIRE": ("빨간색 빨간 주황색 주황", "낮", "11:00–13:00"),
    "EARTH": ("노란색 노란 황토색", "낮", "13:30–15:30"),
    "METAL": ("흰색 흰 은색", "저녁", "16:00–19:00"),
    "WATER": ("검은색 검은 남색", "밤", "잠들기 전"),
}
FIELDS = ("title", "description", "hint")
WORDS = json.loads((RES / "forbidden-words.yml").read_text(encoding="utf-8"))
EMOJI = re.compile(r"[\U0001F000-\U0001FAFF\u2600-\u27BF\uFE0F\u20E3]")
TONE_RULE = re.compile(
    r"충분히|괜찮아요|응원|힘내|특별한|소중한|빛나는|완벽한|진정한|이어질 거예요|기대해 보세요|아니라|중요한 건|답이에요|"
    r"을 가지세요|에 의해|에 있어|할 필요가 있어요|진행해요|확보|당신|습니다|십시오|[!—–·‘’“”\"']|(?:(?:지만|는데|은데|한데)|(?:하|두|놓|보|들|열|접|닫|닦|잡|읽|적|찍|고르|있|붙이|펼치|올리|내리|맞추)고),|"
    r"(?:^|[.] )(?:와[ ,]|정말|멋진|놀라운)|(?:마음|기운|행운|운)이 (?:커지|채워|쌓)|[\U0001f300-\U0001faff]"
)


def dump(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def slots():
    with (HERE / "frames.tsv").open(encoding="utf-8") as source:
        frames = list(csv.DictReader(source, delimiter="\t"))
    result = {}
    for element, (colors, time, _) in ELEMENTS.items():
        for frame in frames:
            means = frame["means"]
            if means != "COLOR" and means != ("REST" if element == "WATER" else "TIME"):
                continue
            code = f"{element.lower()}-{means.lower()}-{frame['frame']}-01"
            if code in result:
                raise ValueError(f"행동 틀 중복: {code}")
            row = dict(frame, element=element)
            for key in FIELDS:
                row[key] = row[key].replace("{색}", colors.split()[0]).replace("{때}", time)
            result[code] = row
    return result


def reason_slots():
    data = json.loads((RES / "saju-reason-templates.yml").read_text(encoding="utf-8"))
    rows = {f"{el}-{means}": {"element": el, "means": means, "text": text}
            for el, pairs in data["templates"].items() for means, text in pairs.items()}
    rows.update({tone: {"tone": tone, "text": text} for tone, text in data["toneLines"].items()})
    return rows


def reason_issues(row, candidate):
    if not isinstance(candidate, dict) or not isinstance(candidate.get("text"), str):
        return ["문장 누락"]
    text = candidate["text"].replace("{time}", "시간")
    limit = (1, 20) if "tone" in row else (20, 40)
    errors = []
    if not limit[0] <= len(text) <= limit[1] or not text.endswith(".") or text.count(".") != 1:
        errors.append("문장 길이 또는 마침표")
    if re.search(r"[{}\r\n]", text) or TONE_RULE.search(text) or EMOJI.search(text):
        errors.append("자리표 또는 말씨")
    masked = text
    for word in WORDS["allowedWords"]:
        masked = masked.replace(word, " " * len(word))
    if any(w in masked for group in WORDS["categories"].values() for w in group):
        errors.append("금칙어")
    if "element" in row:
        el = row["element"]
        names = dict(WOOD="나무", FIRE="불", EARTH="흙", METAL="쇠", WATER="물")
        if names[el] + " 기운" not in text:
            errors.append("기운 이름")
        if row["means"] == "COLOR" and not any(c in text for c in ELEMENTS[el][0].split()):
            errors.append("색 낱말")
    return errors


def issues(row, candidate):
    if "text" in row:
        return reason_issues(row, candidate)
    if not isinstance(candidate, dict) or any(not isinstance(candidate.get(k), str) or not candidate[k].strip() for k in FIELDS):
        return ["필수 칸"]
    title, desc, hint = (candidate[k] for k in FIELDS)
    if len(title) > 20:
        return ["이름 길이 또는 끝맺음"]
    if len(desc) > 60:
        return ["실천 안내 길이 또는 마침표"]
    if len(hint) > 60:
        return ["힌트 또는 특수 문자"]
    text = " ".join((title, desc, hint))
    sentences = re.split(r"(?<=[.!?])\s+", desc)
    masked = text
    for allowed in WORDS["allowedWords"]:
        masked = masked.replace(allowed, " " * len(allowed))
    errors = []

    if not title.endswith("기"):
        errors.append("이름 길이 또는 끝맺음")
    if len(desc) < 20 or len(sentences) > 2 or any(len(s) > 40 or not s.endswith(".") for s in sentences):
        errors.append("실천 안내 길이 또는 마침표")
    if "." in hint or re.search(r"[\r\n{}]", text):
        errors.append("힌트 또는 특수 문자")
    if EMOJI.search(text):
        errors.append("이모지")
    if errors:
        return errors
    for phrase in (part.strip() for part in hint.split(",")):
        if not phrase or not re.search(r"(?<!\w)" + re.escape(phrase) + r"(?:나|에서|으로|처럼|부터|까지|에게|보다|[이가는을를로의에도와과만씩])*(?!\w)", title + " " + desc):
            errors.append(f"본문에 없는 힌트: {phrase}")
    if TONE_RULE.search(text) or any(word in masked for group in WORDS["categories"].values() for word in group):
        errors.append("말씨 또는 금칙어")
    if row["means"] == "COLOR":
        owners = {word: el for el, (colors, _, _) in ELEMENTS.items() for word in colors.split()}
        found = re.findall("|".join(sorted(owners, key=len, reverse=True)), title)
        if {owners[word] for word in found} != {row["element"]}:
            errors.append("색 낱말")
    duration_text = re.sub(r"\d+시\s*\d+분", "", text)
    if any(int(n) > int(row["minutes"]) for n in re.findall(r"(\d+)\s*분", duration_text)):
        errors.append("걸리는 시간")
    return errors


def review_notes(row, candidate):
    if not isinstance(candidate, dict):
        return []
    text = " ".join(v for v in candidate.values() if isinstance(v, str))
    notes = re.findall(r"무조건|반드시|진짜|듬뿍|[가-힣]+며(?=[ ,])|(?:^|[.] )(?:그래서|덕분에|특히)", text)
    if row.get("means") == "TIME":
        expected = ELEMENTS[row["element"]][1]
        notes += [t for t in ("아침", "낮", "저녁", "밤") if t != expected and t in text]
        notes += re.findall(r"(?:오전 |오후 )?\d+시(?:\s*\d+분)?", text)
    return notes


def check(rows):
    for code, row in rows.items():
        errors = issues(row, row)
        if errors:
            raise ValueError(f"{code}: {errors}")
    for element in ELEMENTS:
        group = [row for row in rows.values() if row["element"] == element]
        means = Counter(row["means"] for row in group)
        other = "REST" if element == "WATER" else "TIME"
        if len(group) < 30 or len(group) % 15 or means != {"COLOR": len(group) * 2 // 3, other: len(group) // 3}:
            raise ValueError(f"{element}: 수단별 수량 {means}")
        for tone in ("ACTIVE", "CALM"):
            if sum(row["tone"] in (tone, "ANY") for row in group) < 15:
                raise ValueError(f"{element}: {tone} 후보 부족")
        names = [re.sub(r"[\W_]", "", row["title"]) for row in group]
        sentences = [s for row in group for s in re.split(r"(?<=\.)\s+", row["description"])]
        if len(set(names)) != len(names) or len(set(sentences)) != len(sentences):
            raise ValueError(f"{element}: 이름 또는 문장 중복")
        for ending, maximum in [("수 있어요.", .12), ("세요.", .60)]:
            if sum(s.endswith(ending) for s in sentences) > maximum * len(sentences):
                raise ValueError(f"{element}: 끝맺음 반복 {ending}")


def sql(rows, *, additions=False):
    def quote(s):
        return "'" + s.replace("\\", "\\\\").replace("'", "''") + "'"
    fields = "code element tone means title description writer_hint duration_minutes illustration_url is_active retired_at created_at updated_at".split()
    update = ", ".join(f"{k}=new.{k}" for k in fields if k not in {"element", "means", "code", "created_at"})
    lines = [f"-- {datetime.now(timezone.utc).isoformat()} / {len(rows)} missions", "START TRANSACTION;"]
    for code, r in sorted(rows.items()):
        values = [quote(v) for v in [code, r["element"], r["tone"], r["means"], r["title"], r["description"], r["hint"]]]
        values.extend([r["minutes"], "NULL", "TRUE", "NULL", "NOW(6)", "NOW(6)"])
        clause = "" if additions else f" ON DUPLICATE KEY UPDATE {update}"
        alias = "" if additions else " AS new"
        lines.append(f"INSERT INTO mission ({', '.join(fields)}) VALUES ({', '.join(values)}){alias}{clause};")
    return "\n".join(lines + ["COMMIT;", ""])


def prompts(rows, folder, size):
    folder.mkdir(parents=True, exist_ok=True)
    if "text" in next(iter(rows.values())):
        for code, row in rows.items():
            dump(folder / f"{code}.json", {
                "instruction": "자리마다 서로 다른 후보 세 개를 {코드:[{text},...]} JSON으로 쓴다. 바탕 문장은 20–40자, 기운 이름과 기운을 이어 쓰고 색 수단이면 색을 넣는다. 결 문장은 20자 이내이고 좋고 나쁨을 평가하지 않는다. 자리표는 {time}만 쓴다.",
                "slots": {code: row}, "forbidden": WORDS, "styleExclusions": TONE_RULE.pattern,
            })
        return
    for element, facts in ELEMENTS.items():
        for means in ("COLOR", "TIME", "REST"):
            codes = [k for k, r in rows.items() if r["element"] == element and r["means"] == means]
            for i in range(0, len(codes), size):
                batch = codes[i:i + size]
                payload = {
                    "instruction": "실내에서 혼자 돈 없이 3분 안에 끝낼 행동 하나를 해요체로 쓴다. 쉽게 구할 수 있는 물건을 회원이 직접 고를 수 있게 한다. 휴대폰으로 가능한 행동은 기본 화면이나 기본 기능을 우선하고 특정 소지품, 특정 사진, 별도 앱 설치를 전제하지 않는다. 이모지는 쓰지 않는다. 각 자리의 fixed는 세 후보 모두 지킨다. variable 안에서만 다르게 쓴다. 색 미션에는 시간 제한을 더하지 않는다. 때 미션은 지정 시간대에 하는 행동임을 문구에 드러내고, 시각을 쓰면 제공된 범위 안에서 쓴다. 쉼 미션은 잠들기 전 실내에서 하는 행동 하나로 쓴다.",
                    "format": "{코드: [{title, description, hint}, ...]} JSON으로만 답한다.",
                    "rules": "이름은 20자 이내 기로 끝낸다. 안내는 20–60자, 한두 문장, 문장마다 40자 이내 마침표. 힌트는 제목 또는 안내에 실제로 적은 물건·곳·때 낱말만 그대로 골라 쉼표로 나열한다(60자 이내). 조사는 뺀다. 예를 들어 안내에 연필이 없으면 힌트에도 연필을 쓰지 않는다. 색 이름에 지정 색을 넣는다. 명리 용어와 효험 약속은 쓰지 않는다.",
                    "forbidden": WORDS, "styleExclusions": TONE_RULE.pattern, "elementFacts": facts,
                    "otherTitles": [r["title"] for k, r in rows.items() if r["element"] == element and k not in batch],
                    "slots": {k: rows[k] for k in batch},
                }
                if means == "COLOR":
                    payload["rules"] += " 이모지는 어떤 칸에도 쓰지 않는다. 지정 색 물건, 사진, 앱 아이콘, 그림판, 색상표가 하나도 없는 사람이 즉시 할 수 있어야 한다. 지정 색을 머릿속에 그리거나 색 이름을 사용한다. 도구는 자기 손이나 휴대폰 기본 텍스트 입력까지만 쓴다. 그 색의 실물을 찾거나 만지거나 보라는 지시를 금한다."
                dump(folder / f"{element}-{means}-{i // size + 1}.json", payload)


def generate(rows, prompt_dir, work, model, command):
    """Resume completed batches. Preserve every failed response alongside its prompt."""
    if not command:
        raise ValueError("stdin으로 지시문을 받고 stdout에 JSON을 쓰는 모델 명령이 필요합니다")
    responses = work / "responses"
    responses.mkdir(parents=True, exist_ok=True)
    for path in sorted(prompt_dir.glob("*.json")):
        prompt = json.loads(path.read_text(encoding="utf-8"))
        slots = prompt["slots"]
        accepted = {}
        destination = responses / path.name
        history = work / "attempts" / path.stem
        history.mkdir(parents=True, exist_ok=True)
        signature = {"prompt": prompt, "model": model, "command": command}
        manifest = history / "request.json"
        if manifest.exists() and json.loads(manifest.read_text(encoding="utf-8")) != signature:
            raise ValueError(f"{path.name}: 지시문이나 모델이 달라졌습니다. 새 작업 폴더를 사용하세요")
        dump(manifest, signature)
        if destination.exists():
            continue
        feedback = []
        for attempt in range(1, 4):
            log = history / str(attempt)
            log.mkdir(exist_ok=True)
            pending = {code: row for code, row in slots.items() if code not in accepted}
            request = dict(prompt, slots=pending, retryFeedback=feedback)
            raw = log / "response.txt"
            if raw.exists():
                # Replay the actual request, including older full-batch retries.
                request = json.loads((log / "prompt.json").read_text(encoding="utf-8"))
            else:
                dump(log / "prompt.json", request)
                result = subprocess.run(command, input=json.dumps(request, ensure_ascii=False),
                                        capture_output=True, encoding="utf-8", timeout=300, check=False)
                (log / "stderr.txt").write_text(result.stderr, encoding="utf-8")
                if result.returncode:
                    raise ValueError(f"{path.name}: 모델 명령 실패 (종료 코드 {result.returncode})")
                raw.write_text(result.stdout, encoding="utf-8")
            try:
                options = json.loads(raw.read_text(encoding="utf-8"))
                if not isinstance(options, dict) or options.keys() - request["slots"].keys():
                    raise ValueError("응답 코드가 지시문과 다릅니다")
                feedback = []
                for code in pending:
                    group = options.get(code)
                    if not isinstance(group, list) or len(group) != 3:
                        problems = ["후보 세 개 필요"]
                    elif len({json.dumps(c, sort_keys=True) for c in group}) != 3:
                        problems = ["서로 다른 후보 세 개 필요"]
                    else:
                        problems = [issues(rows[code], candidate) for candidate in group]
                        if not all(problems):
                            accepted[code] = group
                            continue
                    feedback.append({"code": code, "candidates": group, "errors": problems})
                if not feedback:
                    dump(destination, {code: accepted[code] for code in slots})
                    break
            except ValueError as failure:
                feedback = [str(failure)]
            dump(log / "feedback.json", feedback)
        else:
            raise ValueError(f"{path.name}: 재작성 한도 도달. 기록을 보고 행동 틀이나 지시문을 수정하세요")


def candidate_hash(code, candidate):
    payload = json.dumps([code, candidate], ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()


def review(rows, folder):
    candidates = {}
    for path in sorted(folder.glob("*.json")):
        batch = json.loads(path.read_text(encoding="utf-8"))
        for code, options in batch.items():
            if code not in rows or code in candidates or not isinstance(options, list) or len(options) != 3:
                raise ValueError(f"잘못된 코드 또는 후보 수: {code}")
            candidates[code] = [
                {"candidate": option, "sha256": candidate_hash(code, option),
                 "errors": issues(rows[code], option), "review": review_notes(rows[code], option)}
                for option in options
            ]
    if candidates.keys() != rows.keys():
        raise ValueError(f"누락된 자리: {sorted(rows.keys() - candidates.keys())}")
    return candidates


def main():
    parser = argparse.ArgumentParser(__doc__)
    parser.add_argument("--reasons", action="store_true", help="미션 대신 사주 이유 문장 12개를 작성")
    commands = parser.add_subparsers(dest="stage", required=True)
    prompt = commands.add_parser("prompts")
    prompt.add_argument("directory", type=Path)
    prompt.add_argument("--batch-size", type=int, choices=range(1, 11), default=10)
    run = commands.add_parser("generate", help="모델 CLI로 후보 생성, 검사, 최대 두 번 재작성")
    run.add_argument("prompts", type=Path)
    run.add_argument("work", type=Path)
    run.add_argument("model", help="감사 기록에 남길 실제 모델명")
    run.add_argument("command", nargs=argparse.REMAINDER)
    inspect = commands.add_parser("inspect")
    inspect.add_argument("responses", type=Path)
    inspect.add_argument("report", type=Path)
    build = commands.add_parser("build")
    build.add_argument("responses", type=Path)
    build.add_argument("choices", type=Path, help='JSON {code: {"index": 0..2, "reason": "선정 근거", "sha256": "검수한 후보 해시"}}')
    build.add_argument("output", type=Path)
    build.add_argument("--existing-codes", type=Path, help="운영 코드 목록(한 줄에 하나). 기존 코드와 겹치지 않는 자리만 INSERT로 출력")
    draft = commands.add_parser("draft", help="행동 틀의 예시 문장으로 사람 검토 전 SQL 초안을 생성")
    draft.add_argument("output", type=Path)
    args = parser.parse_args()
    rows = reason_slots() if args.reasons else slots()
    if args.stage == "prompts":
        return prompts(rows, args.directory, args.batch_size)
    if args.stage == "generate":
        return generate(rows, args.prompts, args.work, args.model, args.command)
    if args.stage in ("inspect", "build"):
        report = review(rows, args.responses)
        if args.stage == "inspect":
            return dump(args.report, report)
        choices = json.loads(args.choices.read_text(encoding="utf-8"))
        if choices.keys() != rows.keys():
            raise ValueError("모든 자리의 결정이 필요합니다")
        for code, choice in choices.items():
            if type(choice["index"]) != int or choice["index"] not in range(3) or not choice["reason"].strip():
                raise ValueError(f"{code}: 후보 번호와 선정 근거 필요")
            selected = report[code][choice["index"]]
            if choice.get("sha256") != selected["sha256"]:
                raise ValueError(f"{code}: 검수 해시 누락 또는 후보 변경. 검수표를 다시 확인하세요")
            if selected["errors"]:
                raise ValueError(f"{code}: {selected['errors']}")
            rows[code].update({k: selected["candidate"][k] for k in (("text",) if args.reasons else FIELDS)})
    if args.reasons:
        data = {"templates": {}, "toneLines": {}}
        for code, row in rows.items():
            errors = reason_issues(row, row)
            if errors:
                raise ValueError(f"{code}: {errors}")
            if "tone" in row:
                data["toneLines"][row["tone"]] = row["text"]
            else:
                data["templates"].setdefault(row["element"], {})[row["means"]] = row["text"]
        dump(args.output, data)
    else:
        check(rows)
        existing = getattr(args, "existing_codes", None)
        if existing:
            existing_codes = set(existing.read_text(encoding="utf-8").splitlines())
            missing = existing_codes - rows.keys()
            if missing:
                raise ValueError(f"검토 목록에 없는 운영 코드: {sorted(missing)}")
            added = {code: row for code, row in rows.items() if code not in existing_codes}
            if not added:
                raise ValueError("추가할 코드가 없습니다")
            args.output.write_text(sql(added, additions=True), encoding="utf-8")
        else:
            args.output.write_text(sql(rows), encoding="utf-8")


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, OSError) as err:
        sys.exit(str(err))
