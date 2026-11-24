# -*- coding: utf-8 -*-
"""
对 orange-wz 报「IMG 解析失败」的装备（不同 key 表密文），从客户端 Character.nx
（已用正确 key 解好的 dump）读 info 属性生成服务端 XML。

根因：这些 img 魔数 73 f8 51 bc... 与正常 73 f8 6c 77... 不同 = 不同加密 key 表，
不是转码损坏，也不是缺信息——nx 里 67/67 全部完整存在。

生成规则复用 tools/batch_gen_equip_xml.py:80-112（nx type 1=int/2=real/3=string/4=vector），
增加 XML 特殊字符转义。只补缺失，不覆盖。
"""
import os, sys, xml.etree.ElementTree as ET

sys.stdout.reconfigure(encoding="utf-8")
sys.path.insert(0, r"E:\project\MapleStory-Client\tools")
from nx_inspect import Nx

NX = r"E:\MXD\BeiDou-Client-xy\Data\.nxcache\Character.nx"
S9 = r"E:\project\BeiDou-Server_s9\gms-server\wz\Character.wz"
# 67 个 orange-wz 解析失败的 ID（按类别）
FAILS = {
    "Accessory": ["01011004","01011005","01012089","01012091","01012092","01012093","01012094",
                  "01012095","01012135","01012142","01012143","01012144","01012145","01012149",
                  "01012150","01012151","01012152","01012153","01012154","01012155","01012156",
                  "01012159","01012162","01012164","01012167","01012168","01012169","01032310"],
    "Cap": ["01009945"], "Shield": ["01092048"], "Shoes": ["01076057"],
    "TamingMob": ["01983037","01983046","01983052","01983054","01983077","01983147",
                  "01983211","01983212","01983213","01983214","01983215","01983216","01983217",
                  "01983218","01983219","01983220","01983221","01983222","01983362","01983372",
                  "01983390","01983405","01983441","01983514","01983524","01983525","01983526",
                  "01983527","01983528","01983630","01983636","01983637","01983651","01983711",
                  "01983761","01983762"],
}


def esc(v):
    return (str(v).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace('"', "&quot;"))


def clean(v):
    return v.strip().strip("'") if isinstance(v, str) else str(v)


def main():
    nx = Nx(NX)
    gen = skip = 0
    for d, ids in FAILS.items():
        root = nx.find(d)
        if root is None:
            print("NO DIR", d); continue
        idx = {nx.name(c)[:-4]: c for c in nx.children(root)
               if nx.name(c).endswith(".img")}
        for iid in ids:
            out = os.path.join(S9, d, iid + ".img.xml")
            if os.path.exists(out):
                skip += 1; continue
            img = idx.get(iid)
            if img is None:
                print("NO IMG IN NX", d, iid); continue
            info = next((c for c in nx.children(img) if nx.name(c) == "info"), None)
            if info is None:
                print("NO INFO", d, iid); continue
            lines = ['<?xml version="1.0" encoding="UTF-8" standalone="yes"?>',
                     f'<imgdir name="{iid}.img">', "  <imgdir name=\"info\">"]
            for ch in nx.children(info):
                n = nx.name(ch)
                _, _, _, ntype, data, w, h = nx.node(ch)
                if ntype == 1:
                    lines.append(f'    <int name="{esc(n)}" value="{esc(clean(nx.value(ch)))}"/>')
                elif ntype == 2:
                    try:
                        lines.append(f'    <int name="{esc(n)}" value="{int(float(clean(nx.value(ch))))}"/>')
                    except ValueError:
                        pass
                elif ntype == 3:
                    lines.append(f'    <string name="{esc(n)}" value="{esc(clean(nx.value(ch)))}"/>')
                elif ntype == 4:
                    v = clean(nx.value(ch)).strip("()").split(",")
                    if len(v) == 2:
                        lines.append(f'    <vector name="{esc(n)}" x="{esc(v[0].strip())}" y="{esc(v[1].strip())}"/>')
            lines += ["  </imgdir>", "</imgdir>"]
            xml = "\r\n".join(lines) + "\r\n"
            try:
                ET.fromstring(xml)
            except ET.ParseError as e:
                print("SKIP invalid", iid, e); continue
            with open(out, "w", encoding="utf-8", newline="") as f:
                f.write(xml)
            gen += 1
    print(f"generated={gen} skipped_existing={skip}")


if __name__ == "__main__":
    main()
