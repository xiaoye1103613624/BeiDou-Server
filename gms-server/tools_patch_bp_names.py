#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""给服务端 String.wz/Consume.img.xml 补 197 的 22 档突破石名称（幂等，先备份）。"""
import re, io, os, shutil, sys

SRC = r"E:\download\冒险岛TMS280\197\2026-05-16服务端带源码\server197\wz\String.wz\Consume.img.xml"
DST = r"E:\project\BeiDou-Server_s9\gms-server\wz\String.wz\Consume.img.xml"
IDS = list(range(2614000, 2614022))

s197 = io.open(SRC, encoding="utf-8").read()
dst = io.open(DST, encoding="utf-8").read()

entries = []
for i in IDS:
    m = re.search(r'<imgdir name="%d">(.*?)</imgdir>' % i, s197, re.S)
    if not m:
        continue
    name = re.search(r'name="name" value="([^"]*)"', m.group(1))
    desc = re.search(r'name="desc" value="([^"]*)"', m.group(1))
    entries.append((i, name.group(1) if name else "", desc.group(1) if desc else ""))

if not entries:
    print("NO ENTRIES"); sys.exit(1)

# 幂等：若已存在首个 id 则跳过
if '<imgdir name="2614000">' in dst:
    print("ALREADY PATCHED"); sys.exit(0)

block = "".join(
    '    <imgdir name="%d">\n        <string name="name" value="%s" />\n        <string name="desc" value="%s" />\n    </imgdir>\n' % (i, n, d)
    for i, n, d in entries
)
bak = DST + ".bak-bp-20261217"
if not os.path.exists(bak):
    shutil.copyfile(DST, bak)
idx = dst.rfind("</imgdir>")
if idx < 0:
    print("NO ROOT CLOSE"); sys.exit(1)
out = dst[:idx] + block + dst[idx:]
io.open(DST, "w", encoding="utf-8", newline="").write(out)
print("PATCHED", len(entries), "entries; backup:", bak)
