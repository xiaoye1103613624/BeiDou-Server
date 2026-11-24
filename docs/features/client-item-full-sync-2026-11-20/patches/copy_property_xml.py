# -*- coding: utf-8 -*-
"""
从 192 服务端 XML 树复制 s9 缺失的属性 XML（UTF-8，不覆盖已有）。

只复制：客户端有、s9 无、且 192 有的 <cat>/<id>.img.xml。
192 的 XML 与 s9 同为 UTF-8 XMLDomMapleData 格式；canvas 内的 _hash/_inlink 是图片引用，
服务端 getEquipStats 只读 info 下数值字段，不受影响；客户端显示用客户端自己的 img。

默认 dry-run，--apply 才复制。输出迁移清单到 evidence/property_migrated.json。
"""
import os, sys, shutil, json, argparse

sys.stdout.reconfigure(encoding="utf-8")

CLIENT_DATA = r"E:\MXD\BeiDou-Client-xy\Data\Character"
SRC_192 = r"E:\MXD\【2023.8.8江浩生日福利】怀旧岛192整合版\MapleServer192\wz\Character.wz"
S9_CHAR = r"E:\project\BeiDou-Server_s9\gms-server\wz\Character.wz"
OUT = r"E:\project\BeiDou-Server_s9\docs\features\client-item-full-sync-2026-11-20\evidence\property_migrated.json"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--apply", action="store_true")
    args = ap.parse_args()

    migrated = []
    skipped_existing = 0
    no_source = 0
    for cat in os.listdir(CLIENT_DATA):
        cp = os.path.join(CLIENT_DATA, cat)
        if not os.path.isdir(cp):
            continue
        s9d = os.path.join(S9_CHAR, cat)
        os.makedirs(s9d, exist_ok=True) if args.apply else None
        s9exist = set(f for f in os.listdir(s9d) if f.endswith(".img.xml")) if os.path.isdir(s9d) else set()
        srcd = os.path.join(SRC_192, cat)
        for f in os.listdir(cp):
            if not f.endswith(".img"):
                continue
            xmlname = f[:-4] + ".img.xml"
            if xmlname in s9exist:
                skipped_existing += 1
                continue
            sf = os.path.join(srcd, xmlname) if os.path.isdir(srcd) else None
            if not sf or not os.path.exists(sf):
                no_source += 1
                continue
            migrated.append({"cat": cat, "file": xmlname, "src": sf})
            if args.apply:
                shutil.copy2(sf, os.path.join(s9d, xmlname))

    print(("APPLY" if args.apply else "DRY ") + f" migrated={len(migrated)} "
          f"skipped_existing={skipped_existing} no_source_in_192={no_source}")
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump({"count": len(migrated), "skipped_existing": skipped_existing,
                   "no_source": no_source, "files": migrated}, f, ensure_ascii=False, indent=2)
    print("manifest:", OUT)


if __name__ == "__main__":
    main()
