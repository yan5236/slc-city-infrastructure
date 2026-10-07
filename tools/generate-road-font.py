"""从固定 Noto 官方可变 TTF 制作常规字重；FontTools 仅用于制作，不进入模组运行依赖。"""
import argparse
import hashlib
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / ".local/font-tools"))
import fontTools
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont


def build(source):
    """固定所有可变轴并改名，保留原版权与许可表；校验 TrueType、字重和中文后输出哈希清单。"""
    if hashlib.sha256(source.read_bytes()).hexdigest() != "990c807e79c25662a5a9ecf7f971baeb2bf2eab9a559e5ecf15cdfdb8561d21f" or fontTools.version != "4.66.1":
        raise ValueError("Expected the pinned official source and FontTools 4.66.1")
    font = TTFont(source, recalcTimestamp=False)
    if "glyf" not in font or "fvar" not in font:
        raise ValueError("Expected the official variable TrueType source")
    axes = {axis.axisTag: 400 if axis.axisTag == "wght" else axis.defaultValue for axis in font["fvar"].axes}
    font = instantiateVariableFont(font, axes, inplace=True, updateFontNames=True)
    names = {1: "SLCat Road Sans SC", 2: "Regular", 3: "SLCatRoadSansSC-Regular-Noto-400",
             4: "SLCat Road Sans SC Regular", 6: "SLCatRoadSansSC-Regular", 16: "SLCat Road Sans SC", 17: "Regular"}
    for record in list(font["name"].names):
        if record.nameID in names:
            font["name"].setName(names[record.nameID], record.nameID, record.platformID, record.platEncID, record.langID)
    if "fvar" in font or font["OS/2"].usWeightClass != 400 or not all(ord(c) in font.getBestCmap() for c in "公交专用停车"):
        raise ValueError("Static Regular or Chinese coverage validation failed")
    target = ROOT / "src/main/resources/assets/slcatcityfacilities/font/road_sans_sc_regular.ttf"
    target.parent.mkdir(parents=True, exist_ok=True)
    font.save(target)
    metadata = {"source_commit": "f8d157532fbfaeda587e826d4cd5b21a49186f7c",
                "source_path": "Sans/Variable/TTF/NotoSansCJKsc-VF.ttf",
                "source_sha256": hashlib.sha256(source.read_bytes()).hexdigest(),
                "output_sha256": hashlib.sha256(target.read_bytes()).hexdigest(), "bytes": target.stat().st_size,
                "weight": 400, "fonttools": fontTools.version,
                "copyright": sorted({record.toUnicode() for record in font["name"].names if record.nameID == 0})}
    (ROOT / "docs/road-markings/FONTS.json").write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(metadata, ensure_ascii=True), flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    build(parser.parse_args().source)
