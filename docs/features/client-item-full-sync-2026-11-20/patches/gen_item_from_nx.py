# -*- coding: utf-8 -*-
"""从客户端 Item.nx 补 8 个纯数字 ID 的服务端属性 XML（复用 nx_inspect.Nx）。

排除非道具文件：0504_src_restore / 0202bei / 0360~ / 0370~ / 0399~（备份/临时，非道具）。
"""
import os, sys, xml.etree.ElementTree as ET
sys.stdout.reconfigure(encoding="utf-8")
sys.path.insert(0, r"E:\project\MapleStory-Client\tools")
from nx_inspect import Nx

NX = r"E:\MXD\BeiDou-Client-xy\Data\.nxcache\Item.nx"
S9 = r"E:\project\BeiDou-Server_s9\gms-server\wz\Item.wz"
TARGETS = {"Cash": ["0526","0566","0572","0590","0591","0592"],
           "Consume": ["0260"], "Etc": ["0261"]}


def esc(v):
    return (str(v).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace('"', "&quot;"))


def clean(v):
    return v.strip().strip("'") if isinstance(v, str) else str(v)


def main():
    nx = Nx(NX); gen = 0
    for d, ids in TARGETS.items():
        root = nx.find(d)
        if root is None: print("NO DIR", d); continue
        idx = {nx.name(c)[:-4]: c for c in nx.children(root) if nx.name(c).endswith(".img")}
        for iid in ids:
            out = os.path.join(S9, d, iid + ".img.xml")
            if os.path.exists(out): continue
            img = idx.get(iid)
            if img is None: print("NO IMG", d, iid); continue
            info = next((c for c in nx.children(img) if nx.name(c) == "info"), None)
            if info is None: print("NO INFO", d, iid); continue
            lines = ['<?xml version="1.0" encoding="UTF-8" standalone="yes"?>',
                     f'<imgdir name="{iid}.img">', '  <imgdir name="info">']
            for ch in nx.children(info):
                n = nx.name(ch)
                _,_,_,ntype,data,w,h = nx.node(ch)
                if ntype == 1:
                    lines.append(f'    <int name="{esc(n)}" value="{esc(clean(nx.value(ch)))}"/>')
                elif ntype == 2:
                    try: lines.append(f'    <int name="{esc(n)}" value="{int(float(clean(nx.value(ch))))}"/>')
                    except ValueError: pass
                elif ntype == 3:
                    lines.append(f'    <string name="{esc(n)}" value="{esc(clean(nx.value(ch)))}"/>')
                elif ntype == 4:
                    v = clean(nx.value(ch)).strip("()").split(",")
                    if len(v)==2:
                        lines.append(f'    <vector name="{esc(n)}" x="{esc(v[0].strip())}" y="{esc(v[1].strip())}"/>')
            lines += ['  </imgdir>', '</imgdir>']
            xml = "\r\n".join(lines) + "\r\n"
            try: ET.fromstring(xml)
            except ET.ParseError as e: print("BAD XML", iid, e); continue
            with open(out, "w", encoding="utf-8", newline="") as f: f.write(xml)
            gen += 1
    print("generated:", gen)

if __name__ == "__main__": main()
