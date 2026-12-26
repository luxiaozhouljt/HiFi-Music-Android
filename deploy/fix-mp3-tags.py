#!/usr/bin/env python3
"""
StarChord MP3 ID3 Tag Mojibake Batch Cleaner (Source-level permanent fix for Navidrome / PC libraries).

Scans a music directory recursively, detects legacy non-UTF-8 MP3 ID3v1 / ID3v2.3 tags
(GBK / GB18030 / Big5 / Shift-JIS / EUC-KR / UTF-8-in-Latin1 / UTF-8-as-GBK), and
converts them cleanly to standard ID3v2.4 UTF-8 so Navidrome Web UI and every player
display titles, artists, albums, and lyrics accurately.

Usage:
  1. Install mutagen once (if not installed):
       pip install mutagen
  2. Preview changes first (safe read-only dry-run by default):
       python fix-mp3-tags.py "D:\\Music"
  3. Apply permanent UTF-8 rewrite after reviewing the preview:
       python fix-mp3-tags.py "D:\\Music" --apply
  4. Trigger a Navidrome Full Scan afterward to refresh the catalog.
"""

import argparse
import json
import os
import sys
from pathlib import Path

CP1252_TO_BYTE = {
    "\u20ac": 0x80, "\u201a": 0x82, "\u0192": 0x83, "\u201e": 0x84,
    "\u2026": 0x85, "\u2020": 0x86, "\u2021": 0x87, "\u02c6": 0x88,
    "\u2030": 0x89, "\u0160": 0x8a, "\u2039": 0x8b, "\u0152": 0x8c,
    "\u017d": 0x8e, "\u2018": 0x91, "\u2019": 0x92, "\u201c": 0x93,
    "\u201d": 0x94, "\u2022": 0x95, "\u2013": 0x96, "\u2014": 0x97,
    "\u02dc": 0x98, "\u2122": 0x99, "\u0161": 0x9a, "\u203a": 0x9b,
    "\u0153": 0x9c, "\u017e": 0x9e, "\u0178": 0x9f,
}

EXTRA_ALLOWED_PUNCT = set("‐–—…·‘’“”°×÷±☆★♪♫♡♥")


def is_cjk_ideograph(ch: str) -> bool:
    c = ord(ch)
    return (0x4E00 <= c <= 0x9FFF) or (0x3400 <= c <= 0x4DBF)


def is_east_asian_script(ch: str) -> bool:
    c = ord(ch)
    return (
        is_cjk_ideograph(ch)
        or (0x3040 <= c <= 0x309F)
        or (0x30A0 <= c <= 0x30FF)
        or (0xAC00 <= c <= 0xD7AF)
    )


def is_allowed_punct(ch: str) -> bool:
    c = ord(ch)
    return (0x3000 <= c <= 0x303F) or (0xFF00 <= c <= 0xFFEF) or (ch in EXTRA_ALLOWED_PUNCT)


def is_single_byte_char(ch: str) -> bool:
    return ord(ch) <= 0xFF or ch in CP1252_TO_BYTE


def decode_if_valid_east_asian(raw_bytes: bytes, encoding: str, original: str, ratio: int, high_count: int) -> str | None:
    try:
        decoded = raw_bytes.decode(encoding, errors="strict")
    except Exception:
        return None
    if not decoded or decoded == original:
        return None

    script_count = 0
    punct_count = 0
    for ch in decoded:
        c = ord(ch)
        if c < 0x80:
            if c < 0x20 and ch not in ("\n", "\r", "\t"):
                return None
            continue
        if is_east_asian_script(ch):
            script_count += 1
        elif is_allowed_punct(ch):
            punct_count += 1
        else:
            return None

    if script_count == 0:
        return None
    if (script_count + punct_count) * ratio < high_count:
        return None
    return decoded


def score_gb18030(b: bytes) -> int:
    score, i = 0, 0
    while i < len(b):
        if b[i] < 0x80:
            i += 1
            continue
        if i + 1 >= len(b):
            break
        b0, b1 = b[i], b[i + 1]
        if (0xB0 <= b0 <= 0xD7 and 0xA1 <= b1 <= 0xFE) or (b0 in (0xA4, 0xA5) and 0xA1 <= b1 <= 0xFE) or (b0 == 0xA9 and b1 == 0x60):
            score += 4
        elif (0xD8 <= b0 <= 0xF7 and 0xA1 <= b1 <= 0xFE) or (0xA1 <= b0 <= 0xA3 and 0xA1 <= b1 <= 0xFE):
            score += 2
        else:
            score -= 1
        i += 2
    return score


def score_big5(b: bytes) -> int:
    score, i = 0, 0
    while i < len(b):
        if b[i] < 0x80:
            i += 1
            continue
        if i + 1 >= len(b):
            break
        b0, b1 = b[i], b[i + 1]
        if 0xA4 <= b0 <= 0xC6 and 0x40 <= b1 <= 0x7E:
            score += 4
        elif 0xA4 <= b0 <= 0xC6 and 0xA1 <= b1 <= 0xFE:
            score += 3
        elif 0xA1 <= b0 <= 0xA3 and (0x40 <= b1 <= 0x7E or 0xA1 <= b1 <= 0xFE):
            score += 2
        else:
            score -= 1
        i += 2
    return score


def score_sjis(decoded: str) -> int:
    score = 0
    for ch in decoded:
        c = ord(ch)
        if 0x3040 <= c <= 0x30FF:
            score += 4
        elif 0x4E00 <= c <= 0x9FFF:
            score += 2
        elif 0xFF61 <= c <= 0xFF9F:
            score -= 4
    return score


def has_adjacent_double_byte(b: bytes) -> bool:
    i = 0
    while i < len(b) - 1:
        b0, b1 = b[i], b[i + 1]
        is_gb_kr = 0x81 <= b0 <= 0xFE and 0xA1 <= b1 <= 0xFE
        is_big5 = 0xA1 <= b0 <= 0xF9 and (0x40 <= b1 <= 0x7E or 0xA1 <= b1 <= 0xFE)
        is_sjis = (0x81 <= b0 <= 0x9F or 0xE0 <= b0 <= 0xFC) and (0x80 <= b1 <= 0xFC and b1 != 0x7F)
        if is_gb_kr or is_big5 or is_sjis:
            return True
        i += 1
    return False


def repair_single_byte_segment(seg: str) -> str:
    if len(seg) < 2:
        return seg
    raw_bytes = bytearray()
    high_count = 0
    for ch in seg:
        c = ord(ch)
        if c <= 0xFF:
            b = c
        elif ch in CP1252_TO_BYTE:
            b = CP1252_TO_BYTE[ch]
        else:
            return seg
        if b >= 0x80:
            high_count += 1
        raw_bytes.append(b)

    if high_count < 2:
        return seg

    b_bytes = bytes(raw_bytes)
    utf8 = decode_if_valid_east_asian(b_bytes, "utf-8", seg, 3, high_count)
    if utf8 is not None:
        return utf8

    if not has_adjacent_double_byte(b_bytes):
        return seg

    gb = decode_if_valid_east_asian(b_bytes, "gb18030", seg, 2, high_count)
    b5 = decode_if_valid_east_asian(b_bytes, "big5", seg, 2, high_count)
    sj = decode_if_valid_east_asian(b_bytes, "shift_jis", seg, 2, high_count)

    best_text = None
    best_score = 0
    if gb is not None:
        sc = score_gb18030(b_bytes)
        if sc > best_score:
            best_text, best_score = gb, sc
    if b5 is not None:
        sc = score_big5(b_bytes)
        if sc > best_score:
            best_text, best_score = b5, sc
    if sj is not None:
        sc = score_sjis(sj)
        if sc > best_score:
            best_text, best_score = sj, sc
    if best_text is not None:
        return best_text

    kr = decode_if_valid_east_asian(b_bytes, "cp949", seg, 2, high_count)
    if kr is not None and any(0xAC00 <= ord(ch) <= 0xD7AF for ch in kr):
        return kr
    return seg


def repair_utf8_as_gbk(text: str) -> str:
    out = []
    i = 0
    n = len(text)
    while i < n:
        if not is_cjk_ideograph(text[i]):
            out.append(text[i])
            i += 1
            continue
        start = i
        while i < n and (is_cjk_ideograph(text[i]) or is_allowed_punct(text[i])):
            i += 1
        run = text[start:i]
        fixed = None
        if len(run) >= 3:
            try:
                dec = run.encode("gb18030", errors="strict").decode("utf-8", errors="strict")
                if 2 <= len(dec) < len(run):
                    scripts = sum(1 for ch in dec if is_east_asian_script(ch))
                    valid = all(ord(ch) >= 0x80 and (is_east_asian_script(ch) or is_allowed_punct(ch)) for ch in dec)
                    if valid and scripts >= 2:
                        fixed = dec
            except Exception:
                pass
        out.append(fixed if fixed is not None else run)
    return "".join(out)


def repair_mojibake(raw: str) -> str:
    if len(raw) < 2 or all(ord(ch) < 0x80 for ch in raw):
        return raw

    out = []
    i = 0
    n = len(raw)
    while i < n:
        if not is_single_byte_char(raw[i]):
            out.append(raw[i])
            i += 1
            continue
        start = i
        high = 0
        while i < n and is_single_byte_char(raw[i]):
            if ord(raw[i]) >= 0x80:
                high += 1
            i += 1
        seg = raw[start:i]
        out.append(repair_single_byte_segment(seg) if high >= 2 else seg)

    return repair_utf8_as_gbk("".join(out))


TEXT_FRAME_IDS = ("TIT2", "TPE1", "TPE2", "TALB", "TCON", "TCOM", "TIT1", "TIT3", "TPUB")


def process_mp3(path: Path, apply: bool) -> list[dict]:
    from mutagen.id3 import ID3, Encoding, ID3NoHeaderError

    try:
        tags = ID3(str(path))
    except ID3NoHeaderError:
        return []

    changes: list[dict] = []
    dirty = False

    for frame_id in TEXT_FRAME_IDS:
        for frame in tags.getall(frame_id):
            new_texts = []
            frame_changed = False
            for val in getattr(frame, "text", []):
                s = str(val)
                fixed = repair_mojibake(s)
                if fixed != s:
                    frame_changed = True
                    changes.append({"frame": frame_id, "before": s, "after": fixed})
                new_texts.append(fixed)
            if frame_changed:
                frame.text = new_texts
                frame.encoding = Encoding.UTF8
                dirty = True

    for frame_id in ("USLT", "COMM"):
        for frame in tags.getall(frame_id):
            if hasattr(frame, "text") and isinstance(frame.text, str):
                repaired_lines = "\n".join(repair_mojibake(line) for line in frame.text.splitlines())
                if repaired_lines != frame.text:
                    changes.append({"frame": frame_id, "before": frame.text[:60], "after": repaired_lines[:60]})
                    frame.text = repaired_lines
                    frame.encoding = Encoding.UTF8
                    dirty = True

    if dirty and apply:
        # Save as standard ID3v2.4 UTF-8 and remove legacy ID3v1 bytes so Navidrome never falls back to Latin-1 ID3v1
        tags.save(str(path), v1=0, v2_version=4)

    return changes


def main() -> int:
    parser = argparse.ArgumentParser(description="Batch-clean mojibake MP3 ID3 tags to standard ID3v2.4 UTF-8.")
    parser.add_argument("music_dir", help="Root music directory to scan recursively")
    parser.add_argument("--apply", action="store_true", help="Write repaired UTF-8 tags to MP3 files (default is dry-run preview)")
    parser.add_argument("--report", default="", help="Optional JSON report path listing every repaired file")
    args = parser.parse_args()

    try:
        import mutagen  # noqa: F401
    except ImportError:
        print("缺少依赖 mutagen，请先运行：pip install mutagen", file=sys.stderr)
        return 2

    root = Path(args.music_dir)
    if not root.is_dir():
        print(f"目录不存在：{root}", file=sys.stderr)
        return 1

    mode_label = "正式写入 (ID3v2.4 UTF-8)" if args.apply else "预览模式 (--dry-run，不修改任何文件)"
    print(f"=== StarChord MP3 标签乱码批量清洗 [{mode_label}] ===")
    print(f"扫描目录：{root}")

    scanned = 0
    repaired_files = 0
    report_items = []

    for dirpath, _, filenames in os.walk(root):
        for fn in sorted(filenames):
            if not fn.lower().endswith(".mp3"):
                continue
            scanned += 1
            mp3_path = Path(dirpath) / fn
            try:
                changes = process_mp3(mp3_path, apply=args.apply)
            except Exception as exc:
                print(f"[跳过] {mp3_path}: {exc}")
                continue
            if changes:
                repaired_files += 1
                rel = mp3_path.relative_to(root)
                print(f"\n[{repaired_files}] {rel}")
                for ch in changes:
                    print(f"    {ch['frame']}: {ch['before']}  -->  {ch['after']}")
                report_items.append({"file": str(rel), "changes": changes})

    print("\n============================================================")
    print(f"共扫描 MP3：{scanned} 首；发现并{'已修复' if args.apply else '待修复'}：{repaired_files} 首")
    if not args.apply and repaired_files > 0:
        print("确认以上预览结果无误后，加 --apply 参数即可永久写入 UTF-8 标签，随后在 Navidrome 触发一次 Full Scan。")

    if args.report:
        Path(args.report).write_text(json.dumps(report_items, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"已导出报告：{args.report}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
