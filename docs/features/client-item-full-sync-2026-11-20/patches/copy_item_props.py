# -*- coding: utf-8 -*-
"""从 192 服务端 Item.wz XML 复制 s9 缺失的道具属性 XML（UTF-8，不覆盖已有）。"""
import os, sys, shutil, json, argparse
sys.stdout.reconfigure(encoding="utf-8")

CLIENT = r"E:\MXD\BeiDou-Client-xy\Data\Item"
SRC192 = r"E:\MXD\【2023.8.8江浩生日福利】怀旧岛192整合版\MapleServer192\wz\Item.wz"
S9 = r"E:\project\BeiDou-Server_s9\gms-server\wz\Item.wz"
OUT = r"E:\project\BeiDou-Server_s9\docs\features\client-item-full-sync-2026-11-20\evidence\item_migrated.json"

ap = argparse.ArgumentParser(); ap.add_argument("--apply", action="store_true"); args = ap.parse_args()
mig = []
for cat in os.listdir(CLIENT):
    cp = os.path.join(CLIENT, cat)
    if not os.path.isdir(cp): continue
    d = os.path.join(S9, cat); os.makedirs(d, exist_ok=True) if args.apply else None
    have = set(f for f in os.listdir(d) if f.endswith(".img.xml")) if os.path.isdir(d) else set()
    sd = os.path.join(SRC192, cat)
    for f in os.listdir(cp):
        if not f.endswith(".img"): continue
        xn = f[:-4] + ".img.xml"
        if xn in have: continue
        sf = os.path.join(sd, xn) if os.path.isdir(sd) else None
        if sf and os.path.exists(sf):
            mig.append((cat, xn, sf))
            if args.apply: shutil.copy2(sf, os.path.join(d, xn))
print(("APPLY" if args.apply else "DRY ") + f" item migrated={len(mig)}")
with open(OUT, "w", encoding="utf-8") as f:
    json.dump({"count": len(mig), "files": [{"cat": c, "file": x, "src": s} for c, x, s in mig]},
              f, ensure_ascii=False, indent=2)
