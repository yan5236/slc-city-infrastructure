"""校验八目标发布包的元数据、平台隔离和 Java 字节码，不重复业务测试。"""
import json
import struct
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def verify_target(target):
    """检查一个目标的真实发布包，拒绝缺入口、错误版本或混入其他平台。"""
    target_id = target["id"]
    jars = list((ROOT / "versions" / target_id / "build" / "libs").glob("*.jar"))
    jars = [jar for jar in jars if not jar.stem.endswith(("-sources", "-dev", "-javadoc"))]
    assert len(jars) == 1, (target_id, "发布包数量错误", jars)
    with zipfile.ZipFile(jars[0]) as archive:
        names = archive.namelist()
        classes = [name for name in names if name.endswith(".class")]
        assert len(classes) == 3, (target_id, "骨架应仅有三个类", classes)
        assert "top/nanhaiblog/slcattrafficlights/SkeletonBootstrap.class" in names
        opposite = "neoforge" if target["loader"] == "fabric" else "fabric"
        assert not any(f"/platform/{opposite}/" in name for name in names)
        assert not any(name.startswith(("assets/", "data/", "com/example/")) for name in names)
        for name in classes:
            magic, minor, major = struct.unpack(">IHH", archive.read(name)[:8])
            assert magic == 0xCAFEBABE and major == target["java"] + 44, (name, major)
        if target["loader"] == "fabric":
            assert "META-INF/neoforge.mods.toml" not in names
            metadata = json.loads(archive.read("fabric.mod.json"))
            assert metadata["id"] == "slcattrafficlights"
            assert metadata["depends"]["minecraft"] == "=" + target["minecraft"]
            assert metadata["depends"]["java"] == ">=" + str(target["java"])
            assert metadata["depends"]["fabricloader"] == ">=" + target["loaderVersion"]
            assert metadata["depends"]["fabric-api"] == ">=" + target["apiVersion"]
            for entry in metadata["entrypoints"].values():
                assert entry[0].replace(".", "/") + ".class" in names
        else:
            assert "fabric.mod.json" not in names
            metadata = archive.read("META-INF/neoforge.mods.toml").decode("utf-8")
            assert 'modId="slcattrafficlights"' in metadata
            assert f'versionRange="[{target["minecraft"]}]"' in metadata
            assert f'versionRange="[{target["loaderVersion"]}]"' in metadata
            assert "${" not in metadata
    print(f"PASS {target_id}: Java {target['java']}, 3 skeleton classes, {jars[0].name}")


def main():
    """读取唯一目标清单并逐项验证；任一失败即返回非零状态。"""
    targets = json.loads((ROOT / "targets.json").read_text(encoding="utf-8-sig"))
    for target in targets:
        verify_target(target)


if __name__ == "__main__":
    main()
