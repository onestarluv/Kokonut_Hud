"""Builds the 26.3 text shader the way ShaderManagerImpl does, without a server: this folder's template plus what the other
plugins hook in (taken from a server pack that was built from the template of OLD_REV) and the unfold layouts.

py tools/compose_text_shader.py <server pack.zip> <out.zip> [OLD_REV]   (from Kokonut_HUD) -> for SmithyFxPreview / UnfoldPreview
It first rebuilds the shader inside the server pack from the old template; if that is not identical it stops.
"""
import re
import subprocess
import sys
import zipfile

PACK, OUT = sys.argv[1:3]
REV = sys.argv[3] if len(sys.argv) > 3 else "HEAD"
CORE = "betterhud_26_3/assets/minecraft/shaders/core/text."
TEMPLATE = "common-resources/shaders/betterhud_26_3/text."
# ids 101..103 in UnfoldPreview: left edge, top centre, bottom centre
UNFOLD = "".join(f"case {i}:{at}property = 8;break;" for i, at in (
    (101, ""), (102, "xGui = ui.x * 50.0 / 100.0;"), (103, "xGui = ui.x * 50.0 / 100.0;yGui = ui.y * 100.0 / 100.0;")))


def compose(template, tags):
    out = ""
    for s in template.replace("\r\n", "\n").split("\n"):
        found = re.search(r"#([a-zA-Z]+)", s)
        if not s:
            continue
        if found and found.group(1) in tags:
            out += tags[found.group(1)]
            continue
        s = s.strip()
        if not s:
            continue
        if out and s[0] == "#":
            s = ("" if out[-1] == "\n" else "\n") + s + "\n"
        out += s.rsplit("//", 1)[0]
    return out


with zipfile.ZipFile(PACK) as pack, zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as zipped:
    for kind in ("vsh", "fsh"):
        deployed = pack.read(CORE + kind).decode()
        old = subprocess.run(["git", "show", f"{REV}:{TEMPLATE}{kind}"], capture_output=True, check=True).stdout.decode()
        names = [m for m in re.findall(r"#([a-zA-Z]+)", old) if m.startswith(("Create", "Generate"))]
        marked = compose(old, {n: f"\0{n}\0" for n in names})
        parts = re.split("\0(\\w+)\0", marked)
        pattern = "".join(re.escape(p).replace("\\\n", "\\n?") if i % 2 == 0 else f"(?P<{p}>.*?)" for i, p in enumerate(parts))
        match = re.fullmatch(pattern, deployed, re.S)
        assert match, f"{kind}: the pack was not built from {REV}"
        tags = match.groupdict()
        assert compose(old, tags) == deployed, f"{kind}: the rebuilt shader differs from the pack's"
        print(kind, "old shader rebuilt exactly;", {k: len(v) for k, v in tags.items()})
        if "CreateLayout" in tags:
            tags["CreateLayout"] += UNFOLD
        with open(TEMPLATE + kind, encoding="utf-8") as f:
            zipped.writestr(CORE + kind, compose(f.read(), tags))
