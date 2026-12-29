"""Build the offline palette from the pinned Unicode 17 and CLDR 48 sources."""
import hashlib
import json
import re
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "tools/emoji-source"
names, keywords = {}, {}
for name in ("ja.xml", "ja-derived.xml"):
    for node in ET.parse(SOURCE / name).iter("annotation"):
        key = node.attrib["cp"].replace("\ufe0f", "")
        value = "".join(node.itertext())
        if value in ("↑↑↑", "∅∅∅"):
            continue
        if node.attrib.get("type") == "tts":
            names[key] = value
        else:
            keywords[key] = value

groups = {
    "Smileys & Emotion": ("顔・気持ち", "😀"),
    "People & Body": ("人・体", "👋"),
    "Component": ("肌・髪", "🦰"),
    "Animals & Nature": ("動物・自然", "🐱"),
    "Food & Drink": ("食べ物・飲み物", "☕"),
    "Travel & Places": ("旅行・場所", "🚗"),
    "Activities": ("スポーツ・遊び", "⚽"),
    "Objects": ("物", "💡"),
    "Symbols": ("記号", "❤"),
    "Flags": ("旗", "🏳"),
}
entries, current = [], ""
for line in (SOURCE / "emoji-test.txt").read_text(encoding="utf-8").splitlines():
    if line.startswith("# group: "):
        current = line.removeprefix("# group: ")
    match = re.match(r"^([0-9A-F ]+)\s*;\s*(fully-qualified|component)\s*#\s*\S+\s+E[\d.]+\s+(.+)$", line)
    if not match:
        continue
    text = "".join(chr(int(cp, 16)) for cp in match[1].split())
    key = text.replace("\ufe0f", "")
    entries.append([text, list(groups).index(current), names.get(key, match[3]),
                    f"{match[3]} | {keywords.get(key, '')}"])
assert len(entries) == 3953
assert len({entry[0] for entry in entries}) == 3953
catalog = {"version": "17.0", "groups": list(groups.values()), "entries": entries}
destination = ROOT / "app/src/main/assets/emoji/catalog.json"
destination.write_text(json.dumps(catalog, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
sources = {
    "emoji-test.txt": "https://www.unicode.org/Public/17.0.0/emoji/emoji-test.txt",
    "ja.xml": "https://raw.githubusercontent.com/unicode-org/cldr/release-48/common/annotations/ja.xml",
    "ja-derived.xml": "https://raw.githubusercontent.com/unicode-org/cldr/release-48/common/annotationsDerived/ja.xml",
}
manifest = {"unicode": "17.0", "cldr": "48", "count": len(entries), "sources": [
    {"file": name, "url": url, "sha256": hashlib.sha256((SOURCE / name).read_bytes()).hexdigest()}
    for name, url in sources.items()]}
manifest["notoRevision"] = (SOURCE / "noto-revision.txt").read_text().strip()
manifest["fontSha256"] = hashlib.sha256((destination.parent / "NotoColorEmoji.ttf").read_bytes()).hexdigest()
(ROOT / "docs/emoji-sources.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
print(f"Generated {len(entries)} entries; Japanese names: {sum(entry[2] != entry[3].split(' | ')[0] for entry in entries)}")
